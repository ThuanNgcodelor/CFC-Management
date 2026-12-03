package com.cfc.system.office.service;

import com.cfc.system.account.entity.User;
import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.entity.OfficeTypes.EntityType;
import com.cfc.system.office.entity.OfficeTypes.Status;
import com.cfc.system.office.repository.OfficeAttachmentRepository;
import com.cfc.system.office.repository.OfficeCommentRepository;
import com.cfc.system.office.repository.OfficeDocumentRepository;
import com.cfc.system.office.repository.OfficeParticipantRepository;
import com.cfc.system.office.repository.OfficeTaskRepository;
import com.cfc.system.office.service.OfficeAccess.Viewer;
import com.cfc.system.office.service.OfficeDocumentGuard.Loaded;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** "Cất giữ" (archive) and "Đã tạm xóa" (soft delete) — layered on top of status, not statuses themselves. */
@Service
@RequiredArgsConstructor
public class OfficeLifecycleService {

    private final OfficeDocumentGuard guard;
    private final OfficeHistory history;
    private final OfficeDocumentRepository documents;
    private final OfficeParticipantRepository participants;
    private final OfficeAttachmentRepository attachments;
    private final OfficeCommentRepository comments;
    private final OfficeTaskRepository tasks;
    private final OfficePersonalStore personal;

    @Transactional
    public void archive(User user, String id, long rowVersion) {
        Loaded loaded = guard.lock(user, id);
        OfficeDocument document = loaded.document();
        Viewer viewer = loaded.viewer();
        OfficeDocumentGuard.require(guard.manages(document, viewer));
        OfficeConfigService.requireVersion(document.getRowVersion(), rowVersion);
        document.setArchived(true);
        document.setArchivedAt(LocalDateTime.now());
        document.setArchivedBy(viewer.userId());
        document.setUpdatedAt(LocalDateTime.now());
        documents.saveAndFlush(document);
        history.record(EntityType.DOCUMENT, id, "ARCHIVED", viewer.userId(), null, null);
    }

    @Transactional
    public void unarchive(User user, String id, long rowVersion) {
        Loaded loaded = guard.lock(user, id);
        OfficeDocument document = loaded.document();
        Viewer viewer = loaded.viewer();
        OfficeDocumentGuard.require(guard.manages(document, viewer));
        OfficeConfigService.requireVersion(document.getRowVersion(), rowVersion);
        document.setArchived(false);
        document.setArchivedAt(null);
        document.setArchivedBy(null);
        document.setUpdatedAt(LocalDateTime.now());
        documents.saveAndFlush(document);
        history.record(EntityType.DOCUMENT, id, "UNARCHIVED", viewer.userId(), null, null);
    }

    /** DRAFT documents are purged outright; anything else is only ever soft-deleted. */
    @Transactional
    public void trash(User user, String id, long rowVersion) {
        Loaded loaded = guard.lock(user, id);
        OfficeDocument document = loaded.document();
        Viewer viewer = loaded.viewer();
        OfficeDocumentGuard.require(guard.manages(document, viewer));
        OfficeConfigService.requireVersion(document.getRowVersion(), rowVersion);
        if (document.getStatus() == Status.DRAFT) {
            comments.deleteByDocumentId(id);
            tasks.deleteByDocumentId(id);
            attachments.deleteByDocumentId(id);
            participants.deleteByDocumentId(id);
            personal.deleteDocument(id);
            documents.delete(document);
            history.record(EntityType.DOCUMENT, id, "DELETED", viewer.userId(), null, null);
            return;
        }
        document.setDeletedAt(LocalDateTime.now());
        document.setDeletedBy(viewer.userId());
        document.setUpdatedAt(LocalDateTime.now());
        documents.saveAndFlush(document);
        history.record(EntityType.DOCUMENT, id, "TRASHED", viewer.userId(), null, null);
    }

    @Transactional
    public void restore(User user, String id, long rowVersion) {
        Loaded loaded = guard.lock(user, id);
        OfficeDocument document = loaded.document();
        Viewer viewer = loaded.viewer();
        OfficeDocumentGuard.require(guard.manages(document, viewer));
        OfficeConfigService.requireVersion(document.getRowVersion(), rowVersion);
        document.setDeletedAt(null);
        document.setDeletedBy(null);
        document.setUpdatedAt(LocalDateTime.now());
        documents.saveAndFlush(document);
        history.record(EntityType.DOCUMENT, id, "RESTORED", viewer.userId(), null, null);
    }
}
