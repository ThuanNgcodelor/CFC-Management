package com.booking.system.hr.service;

import com.booking.system.hr.api.HrApiException;
import com.booking.system.hr.api.dto.HrHealthPortalDtos;
import com.booking.system.hr.api.dto.HrPageResponse;
import com.booking.system.hr.entity.HrEmployee;
import com.booking.system.hr.entity.HrEmployeeContact;
import com.booking.system.hr.entity.HrHealthPortalImportBatch;
import com.booking.system.hr.entity.HrHealthPortalImportRow;
import com.booking.system.hr.enums.HrHealthPortalBatchStatus;
import com.booking.system.hr.enums.HrHealthPortalEmailStatus;
import com.booking.system.hr.enums.HrHealthPortalMatchStatus;
import com.booking.system.hr.importer.HrHealthPortalWorkbookParser;
import com.booking.system.hr.importer.HrHealthPortalWorkbookParser.ParsedRow;
import com.booking.system.hr.importer.HrImportActor;
import com.booking.system.hr.repository.HrEmployeeContactRepository;
import com.booking.system.hr.repository.HrEmployeeRepository;
import com.booking.system.hr.repository.HrHealthPortalImportBatchRepository;
import com.booking.system.hr.repository.HrHealthPortalImportRowRepository;
import com.booking.system.notification.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class HrHealthPortalImportService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 200;
    private static final String SEND_FAILURE_MESSAGE = "Không thể gửi email.";

    private final HrHealthPortalWorkbookParser parser;
    private final HrEmployeeRepository employeeRepository;
    private final HrEmployeeContactRepository contactRepository;
    private final HrHealthPortalImportBatchRepository batchRepository;
    private final HrHealthPortalImportRowRepository rowRepository;
    private final HrHealthPortalImportPersistence persistence;
    private final EmailService emailService;

    public HrHealthPortalDtos.PreviewResponse preview(MultipartFile file, HrImportActor actor) throws IOException {
        requireManager(actor);
        SourceFile source = readSource(file);
        ResolvedImport resolved = resolve(parser.parse(source.bytes()));
        return previewResponse(source.fileName(), resolved);
    }

    public HrHealthPortalDtos.ConfirmResponse confirm(
            MultipartFile file, Set<Integer> selectedRowNumbers, HrImportActor actor
    ) throws IOException {
        requireManager(actor);
        SourceFile source = readSource(file);
        List<ParsedRow> parsedRows = parser.parse(source.bytes());
        String fileSha256 = sha256(source.bytes());
        rejectPreviouslySent(fileSha256);

        ResolvedImport resolved = resolve(parsedRows);
        Map<Integer, CompletableFuture<Boolean>> deliveries = startDeliveries(resolved.rows(), selectedRowNumbers);
        List<HrHealthPortalImportRow> rows = resolved.rows().stream()
                .map(row -> importRow(
                        row,
                        deliveries.get(row.parsed().rowNumber()),
                        selectedRowNumbers == null || selectedRowNumbers.contains(row.parsed().rowNumber())))
                .toList();
        HrHealthPortalImportBatch batch = batch(source, fileSha256, rows, actor);

        try {
            persistence.saveConfirmed(batch, rows, actor);
        } catch (DataIntegrityViolationException exception) {
            if (batchRepository.existsByFileSha256(fileSha256)) {
                throw duplicateFile();
            }
            throw exception;
        }
        return new HrHealthPortalDtos.ConfirmResponse(
                batchSummary(batch),
                rows.stream().map(HrHealthPortalImportService::rowSummary).toList());
    }

    @Transactional(readOnly = true)
    public HrPageResponse<HrHealthPortalDtos.BatchSummary> batches(int page, int size) {
        PageRequest request = pageRequest(page, size);
        return HrPageResponse.from(
                batchRepository.findAllByOrderByUploadedAtDesc(request),
                HrHealthPortalImportService::batchSummary);
    }

    @Transactional(readOnly = true)
    public HrPageResponse<HrHealthPortalDtos.RowSummary> rows(String batchId, int page, int size) {
        if (batchId == null || batchId.isBlank()) {
            throw HrApiException.badRequest(
                    "HEALTH_PORTAL_BATCH_ID_REQUIRED", "Mã lần gửi Sổ sức khỏe là bắt buộc.");
        }
        if (!batchRepository.existsById(batchId)) {
            throw HrApiException.notFound(
                    "HEALTH_PORTAL_BATCH_NOT_FOUND", "Không tìm thấy lần gửi tài khoản Sổ sức khỏe.");
        }
        return HrPageResponse.from(
                rowRepository.findByBatch_IdOrderByRowNumber(batchId, pageRequest(page, size)),
                HrHealthPortalImportService::rowSummary);
    }

    private ResolvedImport resolve(List<ParsedRow> parsedRows) {
        Map<String, Long> occurrences = parsedRows.stream()
                .map(ParsedRow::employeeCode)
                .filter(code -> code != null && !code.isBlank())
                .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()));
        Set<String> employeeCodes = occurrences.keySet();
        Map<String, HrEmployee> employees = employeesByCode(employeeCodes);
        Map<String, HrEmployeeContact> contacts = contactsByEmployeeId(employees.values());
        Map<String, LocalDateTime> lastSentAt = lastSentAtByCode(employeeCodes);

        List<ResolvedRow> rows = parsedRows.stream()
                .map(row -> resolveRow(row, occurrences, employees, contacts, lastSentAt))
                .toList();
        return new ResolvedImport(rows);
    }

    private Map<String, LocalDateTime> lastSentAtByCode(Set<String> employeeCodes) {
        if (employeeCodes.isEmpty()) {
            return Map.of();
        }
        return rowRepository.findByEmployeeCodeInAndEmailStatus(employeeCodes, HrHealthPortalEmailStatus.SENT)
                .stream()
                .collect(Collectors.toMap(
                        row -> normalizeCode(row.getEmployeeCode()),
                        HrHealthPortalImportRow::getSentAt,
                        (first, second) -> first.isAfter(second) ? first : second));
    }

    private Map<String, HrEmployee> employeesByCode(Set<String> employeeCodes) {
        if (employeeCodes.isEmpty()) {
            return Map.of();
        }
        return employeeRepository.findAllByEmployeeCodeIn(employeeCodes).stream()
                .collect(Collectors.toMap(
                        employee -> normalizeCode(employee.getEmployeeCode()),
                        Function.identity(),
                        (first, ignored) -> first,
                        LinkedHashMap::new));
    }

    private Map<String, HrEmployeeContact> contactsByEmployeeId(Collection<HrEmployee> employees) {
        List<String> employeeIds = employees.stream().map(HrEmployee::getId).toList();
        if (employeeIds.isEmpty()) {
            return Map.of();
        }
        return contactRepository.findAllByEmployeeIdIn(employeeIds).stream()
                .collect(Collectors.toMap(HrEmployeeContact::getEmployeeId, Function.identity()));
    }

    private ResolvedRow resolveRow(
            ParsedRow row,
            Map<String, Long> occurrences,
            Map<String, HrEmployee> employees,
            Map<String, HrEmployeeContact> contacts,
            Map<String, LocalDateTime> lastSentAt
    ) {
        HrEmployee employee = employees.get(normalizeCode(row.employeeCode()));
        LocalDateTime previouslySentAt = lastSentAt.get(normalizeCode(row.employeeCode()));
        if (row.employeeCode() != null && occurrences.getOrDefault(row.employeeCode(), 0L) > 1) {
            return new ResolvedRow(row, HrHealthPortalMatchStatus.DUPLICATE_IN_FILE, employee, null, previouslySentAt);
        }
        String email = clean(row.email());
        if (email == null && employee != null) {
            email = preferredEmail(contacts.get(employee.getId()));
        }
        if (email != null) {
            return new ResolvedRow(row, HrHealthPortalMatchStatus.MATCHED, employee, email, previouslySentAt);
        }
        if (employee == null) {
            return new ResolvedRow(row, HrHealthPortalMatchStatus.EMPLOYEE_NOT_FOUND, null, null, previouslySentAt);
        }
        return new ResolvedRow(row, HrHealthPortalMatchStatus.NO_EMAIL, employee, null, previouslySentAt);
    }

    private Map<Integer, CompletableFuture<Boolean>> startDeliveries(
            List<ResolvedRow> rows, Set<Integer> selectedRowNumbers
    ) {
        Map<Integer, CompletableFuture<Boolean>> deliveries = new HashMap<>();
        rows.stream()
                .filter(row -> row.matchStatus() == HrHealthPortalMatchStatus.MATCHED)
                .filter(row -> selectedRowNumbers == null || selectedRowNumbers.contains(row.parsed().rowNumber()))
                .forEach(row -> deliveries.put(row.parsed().rowNumber(), startDelivery(row)));
        return deliveries;
    }

    private CompletableFuture<Boolean> startDelivery(ResolvedRow row) {
        ParsedRow parsed = row.parsed();
        String greetingName = parsed.fullName() == null ? row.employee().getFullName() : parsed.fullName();
        try {
            return emailService.sendHealthPortalAccountEmail(
                    row.email(), greetingName, parsed.username(), parsed.pin(), parsed.webUrl());
        } catch (RuntimeException exception) {
            log.warn("Không thể khởi tạo tác vụ gửi email Sổ sức khỏe cho dòng {}.",
                    parsed.rowNumber(), exception);
            return CompletableFuture.completedFuture(false);
        }
    }

    private HrHealthPortalImportRow importRow(
            ResolvedRow resolved,
            CompletableFuture<Boolean> delivery,
            boolean selected
    ) {
        ParsedRow parsed = resolved.parsed();
        HrHealthPortalImportRow row = new HrHealthPortalImportRow();
        row.setRowNumber(parsed.rowNumber());
        row.setEmployeeCode(parsed.employeeCode());
        row.setFullNameInFile(parsed.fullName());
        row.setDepartmentInFile(parsed.department());
        row.setUsername(parsed.username());
        row.setWebUrl(parsed.webUrl());
        row.setMatchStatus(resolved.matchStatus());
        row.setEmployee(resolved.employee());
        row.setResolvedEmail(resolved.email());
        applyDeliveryResult(row, delivery, selected);
        return row;
    }

    private void applyDeliveryResult(HrHealthPortalImportRow row, CompletableFuture<Boolean> delivery, boolean selected) {
        if (row.getMatchStatus() != HrHealthPortalMatchStatus.MATCHED) {
            row.setEmailStatus(HrHealthPortalEmailStatus.PENDING);
            return;
        }
        if (!selected) {
            row.setEmailStatus(HrHealthPortalEmailStatus.SKIPPED);
            return;
        }
        try {
            if (delivery != null && Boolean.TRUE.equals(delivery.join())) {
                row.setEmailStatus(HrHealthPortalEmailStatus.SENT);
                row.setSentAt(LocalDateTime.now(ZoneOffset.UTC));
                return;
            }
        } catch (CompletionException exception) {
            log.warn("Tác vụ gửi email Sổ sức khỏe thất bại ở dòng {}.", row.getRowNumber(), exception);
        }
        row.setEmailStatus(HrHealthPortalEmailStatus.FAILED);
        row.setEmailError(SEND_FAILURE_MESSAGE);
    }

    private HrHealthPortalImportBatch batch(
            SourceFile source,
            String fileSha256,
            List<HrHealthPortalImportRow> rows,
            HrImportActor actor
    ) {
        HrHealthPortalImportBatch batch = new HrHealthPortalImportBatch();
        batch.setFileName(source.fileName());
        batch.setFileSha256(fileSha256);
        batch.setUploadedBy(actor.displayName() == null ? actor.subject() : actor.displayName());
        batch.setUploadedAt(LocalDateTime.now(ZoneOffset.UTC));
        batch.setTotalRows(rows.size());
        batch.setMatchedCount(countPersistedMatches(rows, HrHealthPortalMatchStatus.MATCHED));
        batch.setSentCount(countEmailStatuses(rows, HrHealthPortalEmailStatus.SENT));
        batch.setFailedCount(countEmailStatuses(rows, HrHealthPortalEmailStatus.FAILED));
        batch.setStatus(HrHealthPortalBatchStatus.CONFIRMED);
        return batch;
    }

    private HrHealthPortalDtos.PreviewResponse previewResponse(String fileName, ResolvedImport resolved) {
        List<HrHealthPortalDtos.PreviewRowResult> rows = resolved.rows().stream()
                .map(HrHealthPortalImportService::previewRow)
                .toList();
        return new HrHealthPortalDtos.PreviewResponse(
                fileName,
                rows.size(),
                countResolvedMatches(resolved.rows(), HrHealthPortalMatchStatus.MATCHED),
                countResolvedMatches(resolved.rows(), HrHealthPortalMatchStatus.EMPLOYEE_NOT_FOUND),
                countResolvedMatches(resolved.rows(), HrHealthPortalMatchStatus.NO_EMAIL),
                countResolvedMatches(resolved.rows(), HrHealthPortalMatchStatus.DUPLICATE_IN_FILE),
                rows);
    }

    private static HrHealthPortalDtos.PreviewRowResult previewRow(ResolvedRow resolved) {
        ParsedRow row = resolved.parsed();
        return new HrHealthPortalDtos.PreviewRowResult(
                row.rowNumber(), row.employeeCode(), row.fullName(), row.department(), row.username(), row.pin(),
                row.webUrl(), resolved.matchStatus(), employeeId(resolved.employee()), resolved.email(),
                resolved.previouslySentAt());
    }

    private static HrHealthPortalDtos.BatchSummary batchSummary(HrHealthPortalImportBatch batch) {
        return new HrHealthPortalDtos.BatchSummary(
                batch.getId(), batch.getFileName(), batch.getUploadedBy(), batch.getUploadedAt(),
                batch.getTotalRows(), batch.getMatchedCount(), batch.getSentCount(), batch.getFailedCount(),
                batch.getStatus(), batch.getRowVersion());
    }

    private static HrHealthPortalDtos.RowSummary rowSummary(HrHealthPortalImportRow row) {
        return new HrHealthPortalDtos.RowSummary(
                row.getId(), row.getRowNumber(), row.getEmployeeCode(), row.getFullNameInFile(),
                row.getDepartmentInFile(), row.getUsername(), row.getWebUrl(), row.getMatchStatus(),
                employeeId(row.getEmployee()), row.getResolvedEmail(), row.getEmailStatus(),
                row.getEmailError(), row.getSentAt());
    }

    private static int countResolvedMatches(List<ResolvedRow> rows, HrHealthPortalMatchStatus status) {
        return (int) rows.stream().filter(row -> row.matchStatus() == status).count();
    }

    private static int countPersistedMatches(
            List<HrHealthPortalImportRow> rows,
            HrHealthPortalMatchStatus status
    ) {
        return (int) rows.stream().filter(row -> row.getMatchStatus() == status).count();
    }

    private static int countEmailStatuses(
            List<HrHealthPortalImportRow> rows,
            HrHealthPortalEmailStatus status
    ) {
        return (int) rows.stream().filter(row -> row.getEmailStatus() == status).count();
    }

    private void rejectPreviouslySent(String fileSha256) {
        if (batchRepository.existsByFileSha256(fileSha256)) {
            throw duplicateFile();
        }
    }

    private static HrApiException duplicateFile() {
        return HrApiException.conflict(
                "HEALTH_PORTAL_FILE_ALREADY_SENT", "File này đã được gửi trước đó.");
    }

    private static SourceFile readSource(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw HrApiException.badRequest(
                    "HEALTH_PORTAL_FILE_EMPTY", "Vui lòng chọn file Excel tài khoản Sổ sức khỏe.");
        }
        return new SourceFile(safeFileName(file.getOriginalFilename()), file.getBytes());
    }

    private static String safeFileName(String originalFileName) {
        String value = originalFileName == null ? "tai-khoan-so-suc-khoe.xlsx"
                : originalFileName.replace('\\', '/');
        value = value.substring(value.lastIndexOf('/') + 1).trim();
        if (value.isBlank()) {
            return "tai-khoan-so-suc-khoe.xlsx";
        }
        return value.substring(0, Math.min(value.length(), 255));
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("JVM không hỗ trợ SHA-256.", exception);
        }
    }

    private static String preferredEmail(HrEmployeeContact contact) {
        if (contact == null) {
            return null;
        }
        String workEmail = clean(contact.getWorkEmail());
        return workEmail == null ? clean(contact.getPersonalEmail()) : workEmail;
    }

    private static String clean(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String normalizeCode(String value) {
        String cleaned = clean(value);
        return cleaned == null ? null : cleaned.toUpperCase(java.util.Locale.ROOT);
    }

    private static String employeeId(HrEmployee employee) {
        return employee == null ? null : employee.getId();
    }

    private static PageRequest pageRequest(int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        return PageRequest.of(safePage, safeSize);
    }

    private static void requireManager(HrImportActor actor) {
        if (actor == null || !Set.of("ADMIN", "MANAGER").contains(actor.role())) {
            throw HrApiException.forbidden(
                    "HEALTH_PORTAL_MANAGER_REQUIRED",
                    "Chỉ ADMIN hoặc MANAGER được nhập và gửi tài khoản Sổ sức khỏe.");
        }
    }

    private record SourceFile(String fileName, byte[] bytes) {
    }

    private record ResolvedImport(List<ResolvedRow> rows) {
    }

    private record ResolvedRow(
            ParsedRow parsed,
            HrHealthPortalMatchStatus matchStatus,
            HrEmployee employee,
            String email,
            LocalDateTime previouslySentAt
    ) {
    }
}
