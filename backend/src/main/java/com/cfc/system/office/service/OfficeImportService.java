package com.cfc.system.office.service;

import com.cfc.system.account.entity.User;
import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.entity.OfficeAttachment;
import com.cfc.system.office.entity.OfficeCatalog;
import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.entity.OfficeImportBatch;
import com.cfc.system.office.entity.OfficeImportBatchRow;
import com.cfc.system.office.entity.OfficeParticipant;
import com.cfc.system.office.entity.OfficeStorage;
import com.cfc.system.office.entity.OfficeTypes.CatalogCategory;
import com.cfc.system.office.entity.OfficeTypes.Kind;
import com.cfc.system.office.entity.OfficeTypes.ParticipantRole;
import com.cfc.system.office.entity.OfficeTypes.ParticipantSource;
import com.cfc.system.office.entity.OfficeTypes.Status;
import com.cfc.system.office.repository.OfficeAttachmentRepository;
import com.cfc.system.office.repository.OfficeCatalogRepository;
import com.cfc.system.office.repository.OfficeDocumentRepository;
import com.cfc.system.office.repository.OfficeImportBatchRepository;
import com.cfc.system.office.repository.OfficeImportBatchRowRepository;
import com.cfc.system.office.repository.OfficeParticipantRepository;
import com.cfc.system.office.repository.OfficeStorageRepository;
import com.cfc.system.office.service.OfficeAccess.Viewer;
import com.cfc.system.office.service.OfficeImportWorkbookParser.Row;
import com.cfc.system.platform.files.FileStorage;
import com.cfc.system.platform.files.PlatformFile;
import com.cfc.system.platform.files.PlatformFileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bulk-imports already-scanned legacy documents: a metadata workbook plus the matching files,
 * one row per document. Preview only validates; confirm re-validates and then writes. Imported
 * documents are created ISSUED and immutable like any other (see {@link OfficeDocument}), so
 * there is deliberately no undo for a confirmed batch.
 */
@Service
@RequiredArgsConstructor
public class OfficeImportService {

    private final OfficeAccess access;
    private final OfficeCatalogRepository catalogs;
    private final OfficeStorageRepository storages;
    private final OfficeDocumentRepository documents;
    private final OfficeAttachmentRepository attachments;
    private final OfficeParticipantRepository participants;
    private final OfficeImportBatchRepository batches;
    private final OfficeImportBatchRowRepository batchRows;
    private final PlatformFileRepository files;
    private final FileStorage storage;
    private final TransactionTemplate transaction;

    public record PreviewRow(int rowNumber, String fileName, String title, String error) {
    }

    public record PreviewResult(List<PreviewRow> rows, long validCount, long errorCount) {
    }

    public record ImportResult(String batchId, int importedRows) {
    }

    public PreviewResult preview(User user, MultipartFile workbook, List<MultipartFile> uploads) throws IOException {
        Viewer viewer = requireImporter(user);
        Lookups lookups = new Lookups(catalogs.findAllByOrderByCategoryAscNameAsc(), storages.findAll());
        Map<String, MultipartFile> byName = indexFiles(uploads);
        List<Row> rows = parse(workbook);
        List<PreviewRow> result = new ArrayList<>();
        long errorCount = 0;
        for (Row row : rows) {
            String error = validate(row, byName, lookups, viewer);
            if (error != null) {
                errorCount++;
            }
            result.add(new PreviewRow(row.rowNumber(), row.fileName(), row.title(), error));
        }
        return new PreviewResult(result, result.size() - errorCount, errorCount);
    }

    public ImportResult confirm(User user, MultipartFile workbook, List<MultipartFile> uploads) throws IOException {
        Viewer viewer = requireImporter(user);
        Lookups lookups = new Lookups(catalogs.findAllByOrderByCategoryAscNameAsc(), storages.findAll());
        Map<String, MultipartFile> byName = indexFiles(uploads);
        List<Row> rows = parse(workbook);
        if (rows.isEmpty()) {
            throw OfficeException.badRequest("Không có dòng dữ liệu nào để nhập.");
        }
        for (Row row : rows) {
            String error = validate(row, byName, lookups, viewer);
            if (error != null) {
                throw OfficeException.badRequest("Dòng " + row.rowNumber() + ": " + error);
            }
        }
        // Hash + store every file outside any transaction; persistence below is a single short write.
        List<Prepared> prepared = new ArrayList<>();
        for (Row row : rows) {
            MultipartFile upload = byName.get(normalize(row.fileName()));
            String name = OfficeFileRules.safeName(upload.getOriginalFilename());
            String contentType;
            try (InputStream header = upload.getInputStream()) {
                contentType = OfficeFileRules.requireSupported(name, upload.getSize(), header);
            }
            FileStorage.StoredContent content;
            try (InputStream body = upload.getInputStream()) {
                content = storage.store(body);
            }
            prepared.add(new Prepared(row, new PlatformFile(content.sha256(), content.sizeBytes(), name, contentType,
                    viewer.userId())));
        }
        String sourceFileName = OfficeFileRules.safeName(workbook.getOriginalFilename());
        return transaction.execute(status -> persist(viewer, sourceFileName, prepared, lookups));
    }

    private ImportResult persist(Viewer viewer, String sourceFileName, List<Prepared> prepared, Lookups lookups) {
        List<PlatformFile> savedFiles = files.saveAll(prepared.stream().map(Prepared::file).toList());
        LocalDateTime now = LocalDateTime.now();
        List<OfficeDocument> newDocuments = new ArrayList<>();
        List<OfficeAttachment> newAttachments = new ArrayList<>();
        List<OfficeParticipant> newParticipants = new ArrayList<>();
        for (int index = 0; index < prepared.size(); index++) {
            Row row = prepared.get(index).row();
            OfficeDocument document = new OfficeDocument();
            document.setKind(kindFromLabel(row.kindText()));
            document.setTypeId(lookups.typeId(row.typeName()));
            document.setStorageId(lookups.storageId(row.storageName()));
            document.setTitle(row.title().trim());
            document.setDocumentNumber(blankToNull(row.documentNumber()));
            document.setSenderUnit(blankToNull(row.senderUnit()));
            document.setIssueDate(parseDate(row.issueDateText()));
            document.setStatus(Status.ISSUED);
            document.setCreatedBy(viewer.userId());
            document.setCreatedAt(now);
            document.setUpdatedAt(now);
            newDocuments.add(document);
        }
        newDocuments = documents.saveAll(newDocuments);
        for (int index = 0; index < newDocuments.size(); index++) {
            OfficeDocument document = newDocuments.get(index);
            PlatformFile file = savedFiles.get(index);
            OfficeAttachment attachment = new OfficeAttachment();
            attachment.setDocumentId(document.getId());
            attachment.setFileId(file.getId());
            attachment.setCreatedAt(now);
            newAttachments.add(attachment);
            OfficeParticipant drafter = new OfficeParticipant();
            drafter.setDocumentId(document.getId());
            drafter.setUserId(viewer.userId());
            drafter.setRole(ParticipantRole.DRAFTER);
            drafter.setSource(ParticipantSource.SYSTEM);
            drafter.setAddedBy(viewer.userId());
            drafter.setCreatedAt(now);
            newParticipants.add(drafter);
        }
        attachments.saveAll(newAttachments);
        participants.saveAll(newParticipants);

        OfficeImportBatch batch = new OfficeImportBatch();
        batch.setSourceFileName(sourceFileName);
        batch.setTotalRows(prepared.size());
        batch.setImportedRows(newDocuments.size());
        batch.setCreatedBy(viewer.userId());
        batch.setCreatedAt(now);
        batch = batches.save(batch);
        List<OfficeImportBatchRow> rows = new ArrayList<>();
        for (int index = 0; index < prepared.size(); index++) {
            OfficeImportBatchRow row = new OfficeImportBatchRow();
            row.setBatchId(batch.getId());
            row.setDocumentId(newDocuments.get(index).getId());
            row.setRowNumber(prepared.get(index).row().rowNumber());
            row.setFileName(prepared.get(index).row().fileName());
            rows.add(row);
        }
        batchRows.saveAll(rows);
        return new ImportResult(batch.getId(), newDocuments.size());
    }

    private record Prepared(Row row, PlatformFile file) {
    }

    private String validate(Row row, Map<String, MultipartFile> byName, Lookups lookups, Viewer viewer) {
        if (row.fileName().isBlank() || !byName.containsKey(normalize(row.fileName()))) {
            return "Không tìm thấy tệp \"" + row.fileName() + "\" trong các tệp đã tải lên.";
        }
        if (row.title().isBlank()) {
            return "Thiếu tên văn bản.";
        }
        if (row.title().length() > 500) {
            return "Tên văn bản tối đa 500 ký tự.";
        }
        if (kindFromLabel(row.kindText()) == null) {
            return "Kiểu văn bản \"" + row.kindText() + "\" không hợp lệ (Văn bản đến/đi/nội bộ/Thông báo).";
        }
        String typeId = lookups.typeId(row.typeName());
        if (typeId == null) {
            return "Không tìm thấy loại văn bản \"" + row.typeName() + "\".";
        }
        String storageId = lookups.storageId(row.storageName());
        if (storageId == null) {
            return "Không tìm thấy kho lưu trữ \"" + row.storageName() + "\".";
        }
        if (!viewer.manages(storageId)) {
            return "Không có quyền quản lý kho \"" + row.storageName() + "\".";
        }
        if (!row.issueDateText().isBlank() && parseDate(row.issueDateText()) == null) {
            return "Ngày ban hành \"" + row.issueDateText() + "\" không đúng định dạng dd/MM/yyyy.";
        }
        return null;
    }

    private static List<Row> parse(MultipartFile workbook) throws IOException {
        try (InputStream input = workbook.getInputStream()) {
            return OfficeImportWorkbookParser.parse(input);
        }
    }

    private static Map<String, MultipartFile> indexFiles(List<MultipartFile> uploads) {
        if (uploads.size() > OfficeImportWorkbookParser.MAX_ROWS) {
            throw OfficeException.badRequest("Chỉ nhập tối đa " + OfficeImportWorkbookParser.MAX_ROWS + " tệp mỗi lần.");
        }
        Map<String, MultipartFile> byName = new HashMap<>();
        for (MultipartFile upload : uploads) {
            byName.put(normalize(OfficeFileRules.safeName(upload.getOriginalFilename())), upload);
        }
        return byName;
    }

    private static String normalize(String fileName) {
        return fileName.trim().toLowerCase(Locale.ROOT);
    }

    private Viewer requireImporter(User user) {
        Viewer viewer = access.viewer(user);
        if (!viewer.admin() && !viewer.clerk()) {
            throw OfficeException.forbidden("Chỉ văn thư hoặc quản trị Office được nhập văn bản hàng loạt.");
        }
        return viewer;
    }

    private static Kind kindFromLabel(String label) {
        String value = label == null ? "" : label.trim();
        for (Kind kind : Kind.values()) {
            if (kind.name().equalsIgnoreCase(value)) {
                return kind;
            }
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "văn bản đến" -> Kind.INCOMING;
            case "văn bản đi" -> Kind.OUTGOING;
            case "văn bản nội bộ" -> Kind.INTERNAL;
            case "thông báo" -> Kind.ANNOUNCEMENT;
            default -> null;
        };
    }

    private static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim(), OfficeImportWorkbookParser.DATE_FORMAT);
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static final class Lookups {
        private final Map<String, String> types = new HashMap<>();
        private final Map<String, String> storageIds = new HashMap<>();

        Lookups(List<OfficeCatalog> catalogRows, List<OfficeStorage> storageRows) {
            for (OfficeCatalog catalog : catalogRows) {
                if (catalog.isActive() && catalog.getCategory() == CatalogCategory.DOCUMENT_TYPE) {
                    types.put(normalize(catalog.getName()), catalog.getId());
                }
            }
            for (OfficeStorage row : storageRows) {
                if (row.isActive()) {
                    storageIds.put(normalize(row.getName()), row.getId());
                }
            }
        }

        String typeId(String name) {
            return types.get(normalize(name));
        }

        String storageId(String name) {
            return storageIds.get(normalize(name));
        }
    }
}
