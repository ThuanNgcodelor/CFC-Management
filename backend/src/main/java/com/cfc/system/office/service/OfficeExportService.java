package com.cfc.system.office.service;

import com.cfc.system.account.entity.User;
import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.entity.OfficeAttachment;
import com.cfc.system.office.entity.OfficeCatalog;
import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.entity.OfficeStorage;
import com.cfc.system.office.entity.OfficeTypes.Kind;
import com.cfc.system.office.entity.OfficeTypes.Status;
import com.cfc.system.office.repository.OfficeAttachmentRepository;
import com.cfc.system.office.repository.OfficeCatalogRepository;
import com.cfc.system.office.repository.OfficeDocumentRepository;
import com.cfc.system.office.repository.OfficeStorageRepository;
import com.cfc.system.office.service.OfficeAccess.Viewer;
import com.cfc.system.office.service.OfficeDocumentQueries.Filter;
import com.cfc.system.office.service.OfficeDocumentQueries.Queue;
import com.cfc.system.office.service.OfficeDocumentQueries.Result;
import com.cfc.system.platform.files.FileStorage;
import com.cfc.system.platform.files.PlatformFile;
import com.cfc.system.platform.files.PlatformFileRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Exports the document grid the viewer already sees in the list, nothing more. */
@Service
@RequiredArgsConstructor
public class OfficeExportService {

    static final int MAX_ROWS = 5000;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String[] HEADERS = {"Mã số văn bản", "Tên văn bản", "Trạng thái", "Có đính kèm",
            "Kiểu văn bản", "Ngày ban hành", "Loại văn bản", "Nhóm nội dung", "Kho lưu trữ"};

    private final OfficeAccess access;
    private final OfficeDocumentQueries queries;
    private final OfficeDocumentRepository documents;
    private final OfficeAttachmentRepository attachments;
    private final OfficeCatalogRepository catalogs;
    private final OfficeStorageRepository storages;
    private final PlatformFileRepository files;
    private final FileStorage storage;
    private final TransactionTemplate transaction;

    public enum Mode {EXCEL, ZIP}

    public record ExportFile(String fileName, byte[] content) {
    }

    private record ExportData(List<OfficeDocument> rows, List<OfficeAttachment> attachmentRows,
                              Map<String, PlatformFile> fileMetadata) {
    }

    public ExportFile export(User user, Mode mode, Queue queue, String storageId, Kind kind, Status status,
                             String typeId, String groupId, String senderGroupId, String keyword,
                             List<String> documentIds) {
        ExportData data = transaction.execute(ignored -> gather(user, queue, storageId, kind, status, typeId,
                groupId, senderGroupId, keyword, documentIds));
        String stamp = "van-ban-" + LocalDate.now();
        return mode == Mode.ZIP ? new ExportFile(stamp + ".zip", zip(data))
                : new ExportFile(stamp + ".xlsx", workbook(data));
    }

    private ExportData gather(User user, Queue queue, String storageId, Kind kind, Status status, String typeId,
                              String groupId, String senderGroupId, String keyword, List<String> documentIds) {
        Viewer viewer = access.viewer(user);
        List<OfficeDocument> rows = documentIds != null && !documentIds.isEmpty()
                ? bySelectedIds(viewer, documentIds)
                : byFilter(viewer, queue, storageId, kind, status, typeId, groupId, senderGroupId, keyword);
        Set<String> ids = rows.stream().map(OfficeDocument::getId).collect(Collectors.toSet());
        List<OfficeAttachment> attachmentRows = ids.isEmpty() ? List.of()
                : attachments.findByDocumentIdInOrderByDocumentIdAscCreatedAtAsc(ids);
        Map<String, PlatformFile> fileMetadata = files.findAllById(
                        attachmentRows.stream().map(OfficeAttachment::getFileId).distinct().toList()).stream()
                .collect(Collectors.toMap(PlatformFile::getId, Function.identity()));
        return new ExportData(rows, attachmentRows, fileMetadata);
    }

    private List<OfficeDocument> bySelectedIds(Viewer viewer, List<String> documentIds) {
        if (documentIds.size() > MAX_ROWS) {
            throw OfficeException.badRequest("Chỉ xuất tối đa " + MAX_ROWS + " văn bản mỗi lần.");
        }
        // Người dùng chỉ xuất được văn bản họ vốn đã thấy được trong danh sách (OfficeDocumentQueries).
        Set<String> visible = documentIds.stream().filter(id -> queries.canView(viewer, id))
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
        List<OfficeDocument> rows = documents.findAllById(visible);
        rows.sort(Comparator.comparing(OfficeDocument::getCreatedAt).reversed());
        return rows;
    }

    private List<OfficeDocument> byFilter(Viewer viewer, Queue queue, String storageId, Kind kind, Status status,
                                          String typeId, String groupId, String senderGroupId, String keyword) {
        Set<String> scope = storageId == null || storageId.isBlank() ? null
                : OfficeAccess.withDescendants(storages.findAll(), List.of(storageId));
        Result result = queries.search(viewer,
                new Filter(queue, scope, kind, status, typeId, groupId, senderGroupId, keyword, null, null), 0, MAX_ROWS);
        if (result.total() > MAX_ROWS) {
            throw OfficeException.badRequest("Bộ lọc hiện tại có " + result.total() + " văn bản, vượt quá "
                    + MAX_ROWS + " mỗi lần xuất. Hãy lọc hẹp hơn hoặc chọn từng văn bản.");
        }
        return result.content();
    }

    private byte[] workbook(ExportData data) {
        List<OfficeDocument> rows = data.rows();
        Set<String> withAttachments = data.attachmentRows().stream().map(OfficeAttachment::getDocumentId)
                .collect(Collectors.toSet());
        Map<String, String> typeNames = names(catalogs.findAllById(
                rows.stream().map(OfficeDocument::getTypeId).distinct().toList()));
        Map<String, String> groupNames = names(catalogs.findAllById(
                rows.stream().map(OfficeDocument::getGroupId).filter(java.util.Objects::nonNull).distinct().toList()));
        Map<String, String> storageNames = storageNames(storages.findAllById(
                rows.stream().map(OfficeDocument::getStorageId).distinct().toList()));

        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Văn bản");
            CellStyle headerStyle = headerStyle(workbook);
            Row header = sheet.createRow(0);
            for (int column = 0; column < HEADERS.length; column++) {
                Cell cell = header.createCell(column);
                cell.setCellValue(HEADERS[column]);
                cell.setCellStyle(headerStyle);
            }
            int rowIndex = 1;
            for (OfficeDocument document : rows) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(blank(document.getDocumentNumber()));
                row.createCell(1).setCellValue(blank(document.getTitle()));
                row.createCell(2).setCellValue(statusLabel(document.getStatus()));
                row.createCell(3).setCellValue(withAttachments.contains(document.getId()) ? "Có" : "Không");
                row.createCell(4).setCellValue(kindLabel(document.getKind()));
                row.createCell(5).setCellValue(document.getIssueDate() == null ? ""
                        : document.getIssueDate().format(DATE_FORMAT));
                row.createCell(6).setCellValue(blank(typeNames.get(document.getTypeId())));
                row.createCell(7).setCellValue(blank(groupNames.get(document.getGroupId())));
                row.createCell(8).setCellValue(blank(storageNames.get(document.getStorageId())));
            }
            for (int column = 0; column < HEADERS.length; column++) {
                sheet.autoSizeColumn(column);
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            workbook.write(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Không thể tạo file Excel xuất văn bản.", exception);
        }
    }

    /** Excel sheet plus every selected document's attachments, one folder per document. File reads happen here,
     * after the gathering transaction has already closed (FileStorage is called outside any DB transaction). */
    private byte[] zip(ExportData data) {
        Map<String, List<OfficeAttachment>> byDocument = data.attachmentRows().stream()
                .collect(Collectors.groupingBy(OfficeAttachment::getDocumentId, LinkedHashMap::new, Collectors.toList()));
        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("danh-sach-van-ban.xlsx"));
            zip.write(workbook(data));
            zip.closeEntry();
            Set<String> usedFolders = new HashSet<>();
            for (OfficeDocument document : data.rows()) {
                String folder = uniqueFolder(document, usedFolders);
                for (OfficeAttachment attachment : byDocument.getOrDefault(document.getId(), List.of())) {
                    PlatformFile file = data.fileMetadata().get(attachment.getFileId());
                    if (file == null) {
                        continue;
                    }
                    zip.putNextEntry(new ZipEntry(folder + "/" + safeFileName(file.getFileName())));
                    Files.copy(storage.locate(file.getSha256()), zip);
                    zip.closeEntry();
                }
            }
            zip.finish();
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Không thể tạo file zip xuất văn bản.", exception);
        }
    }

    private static String uniqueFolder(OfficeDocument document, Set<String> used) {
        String base = safeFileName(Objects.requireNonNullElse(blank(document.getDocumentNumber()).isBlank()
                ? document.getId() : document.getDocumentNumber(), document.getId()));
        String folder = base;
        int suffix = 2;
        while (!used.add(folder)) {
            folder = base + "-" + suffix++;
        }
        return folder;
    }

    private static String safeFileName(String value) {
        String cleaned = value == null ? "file" : value.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
        return cleaned.isBlank() ? "file" : cleaned;
    }

    private static CellStyle headerStyle(XSSFWorkbook workbook) {
        Font font = workbook.createFont();
        font.setBold(true);
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        return style;
    }

    private static Map<String, String> names(List<OfficeCatalog> values) {
        return values.stream().collect(Collectors.toMap(OfficeCatalog::getId, OfficeCatalog::getName));
    }

    private static Map<String, String> storageNames(List<OfficeStorage> values) {
        return values.stream().collect(Collectors.toMap(OfficeStorage::getId, OfficeStorage::getName));
    }

    private static String blank(String value) {
        return value == null ? "" : value;
    }

    private static String statusLabel(Status status) {
        return switch (status) {
            case DRAFT -> "Nháp";
            case PENDING_APPROVAL -> "Chờ duyệt";
            case REJECTED -> "Từ chối";
            case ISSUED -> "Đã ban hành";
            case REVOKED -> "Đã thu hồi";
        };
    }

    private static String kindLabel(Kind kind) {
        return switch (kind) {
            case INCOMING -> "Văn bản đến";
            case OUTGOING -> "Văn bản đi";
            case INTERNAL -> "Văn bản nội bộ";
            case ANNOUNCEMENT -> "Thông báo";
        };
    }
}
