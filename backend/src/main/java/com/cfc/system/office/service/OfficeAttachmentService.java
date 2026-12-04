package com.cfc.system.office.service;

import com.cfc.system.account.entity.User;
import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.entity.OfficeAttachment;
import com.cfc.system.office.entity.OfficeTypes.EntityType;
import com.cfc.system.office.repository.OfficeAttachmentRepository;
import com.cfc.system.office.service.OfficeDocumentGuard.Loaded;
import com.cfc.system.platform.files.FileStorage;
import com.cfc.system.platform.files.PlatformFile;
import com.cfc.system.platform.files.PlatformFileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** File bytes are read, checked and stored before any transaction is opened. */
@Service
@RequiredArgsConstructor
public class OfficeAttachmentService {

    private final OfficeDocumentGuard guard;
    private final OfficeHistory history;
    private final OfficeAttachmentRepository attachments;
    private final PlatformFileRepository files;
    private final FileStorage storage;
    private final TransactionTemplate transaction;

    public record Download(Path path, String fileName, String contentType, long sizeBytes) {
    }

    public void upload(User user, String documentId, List<MultipartFile> uploads) throws IOException {
        if (uploads.isEmpty() || uploads.size() > OfficeFileRules.MAX_FILES) {
            throw OfficeException.badRequest("Mỗi lần tải lên từ 1 đến " + OfficeFileRules.MAX_FILES + " tệp.");
        }
        // Kiểm tra quyền trước khi ghi đĩa; kiểm tra lại khi đã khóa văn bản.
        Loaded before = guard.view(user, documentId);
        OfficeDocumentGuard.require(guard.canEdit(before.document(), before.viewer()));
        List<PlatformFile> stored = new ArrayList<>();
        for (MultipartFile upload : uploads) {
            stored.add(store(upload, user.getId()));
        }
        transaction.executeWithoutResult(status -> attach(user, documentId, stored));
    }

    public void remove(User user, String documentId, String attachmentId) {
        transaction.executeWithoutResult(status -> {
            Loaded loaded = guard.lock(user, documentId);
            OfficeDocumentGuard.require(guard.canEdit(loaded.document(), loaded.viewer()));
            OfficeAttachment attachment = require(documentId, attachmentId);
            attachments.delete(attachment);
            history.record(EntityType.DOCUMENT, documentId, "FILE_REMOVED", loaded.viewer().userId(), null,
                    files.findById(attachment.getFileId()).map(PlatformFile::getFileName).orElse(null));
        });
    }

    public Download open(User user, String documentId, String attachmentId, boolean download) throws IOException {
        PlatformFile file = transaction.execute(status -> {
            Loaded loaded = guard.view(user, documentId);
            PlatformFile found = files.findById(require(documentId, attachmentId).getFileId())
                    .orElseThrow(() -> OfficeException.notFound("Không tìm thấy tệp."));
            if (download) {
                history.record(EntityType.DOCUMENT, documentId, "FILE_DOWNLOADED", loaded.viewer().userId(), null,
                        found.getFileName());
            }
            return found;
        });
        return new Download(storage.locate(file.getSha256()), file.getFileName(), file.getContentType(),
                file.getSizeBytes());
    }

    /** No-login "Mở văn bản" link: caller (OfficeViewLinkService) has already re-checked the document is viewable. */
    public Download openPublic(String documentId, String attachmentId) throws IOException {
        PlatformFile file = files.findById(require(documentId, attachmentId).getFileId())
                .orElseThrow(() -> OfficeException.notFound("Không tìm thấy tệp."));
        return new Download(storage.locate(file.getSha256()), file.getFileName(), file.getContentType(),
                file.getSizeBytes());
    }

    private PlatformFile store(MultipartFile upload, String userId) throws IOException {
        String name = OfficeFileRules.safeName(upload.getOriginalFilename());
        String contentType;
        try (InputStream header = upload.getInputStream()) {
            contentType = OfficeFileRules.requireSupported(name, upload.getSize(), header);
        }
        FileStorage.StoredContent content;
        try (InputStream body = upload.getInputStream()) {
            content = storage.store(body);
        }
        return new PlatformFile(content.sha256(), content.sizeBytes(), name, contentType, userId);
    }

    private void attach(User user, String documentId, List<PlatformFile> stored) {
        Loaded loaded = guard.lock(user, documentId);
        OfficeDocumentGuard.require(guard.canEdit(loaded.document(), loaded.viewer()));
        if (attachments.countByDocumentId(documentId) + stored.size() > OfficeFileRules.MAX_FILES) {
            throw OfficeException.badRequest("Mỗi văn bản tối đa " + OfficeFileRules.MAX_FILES + " tệp đính kèm.");
        }
        List<OfficeAttachment> rows = new ArrayList<>();
        for (PlatformFile file : files.saveAll(stored)) {
            OfficeAttachment row = new OfficeAttachment();
            row.setDocumentId(documentId);
            row.setFileId(file.getId());
            row.setCreatedAt(LocalDateTime.now());
            rows.add(row);
        }
        attachments.saveAll(rows);
        history.record(EntityType.DOCUMENT, documentId, "FILES_ADDED", loaded.viewer().userId(), null,
                stored.size() + " tệp");
    }

    private OfficeAttachment require(String documentId, String attachmentId) {
        return attachments.findById(attachmentId).filter(row -> row.getDocumentId().equals(documentId))
                .orElseThrow(() -> OfficeException.notFound("Không tìm thấy tệp."));
    }
}
