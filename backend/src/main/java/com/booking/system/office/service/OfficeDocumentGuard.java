package com.booking.system.office.service;

import com.booking.system.account.entity.User;
import com.booking.system.office.api.OfficeException;
import com.booking.system.office.entity.OfficeDocument;
import com.booking.system.office.entity.OfficeParticipant;
import com.booking.system.office.entity.OfficeTypes.ParticipantRole;
import com.booking.system.office.entity.OfficeTypes.ParticipantSource;
import com.booking.system.office.entity.OfficeTypes.Status;
import com.booking.system.office.repository.OfficeDocumentRepository;
import com.booking.system.office.repository.OfficeParticipantRepository;
import com.booking.system.office.service.OfficeAccess.Viewer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Loading, permission checks and participant bookkeeping shared by the document services. */
@Component
@RequiredArgsConstructor
public class OfficeDocumentGuard {

    private final OfficeAccess access;
    private final OfficeDocumentQueries queries;
    private final OfficeDocumentRepository documents;
    private final OfficeParticipantRepository participants;

    record Loaded(OfficeDocument document, Viewer viewer) {
    }

    Loaded view(User user, String documentId) {
        Viewer viewer = requireVisible(user, documentId);
        return new Loaded(documents.findById(documentId).orElseThrow(OfficeDocumentGuard::missing), viewer);
    }

    /** Locks the row; must run inside the caller's transaction. */
    Loaded lock(User user, String documentId) {
        OfficeDocument document = documents.findForUpdate(documentId).orElseThrow(OfficeDocumentGuard::missing);
        return new Loaded(document, requireVisible(user, documentId));
    }

    /**
     * Like {@link #lock}, but an approver or delegate who lost the race still reaches the status
     * check and gets "already handled" instead of "not found".
     */
    Loaded lockForDecision(User user, String documentId) {
        OfficeDocument document = documents.findForUpdate(documentId).orElseThrow(OfficeDocumentGuard::missing);
        Viewer viewer = access.viewer(user);
        if (!queries.decidesFor(viewer, documentId) && !queries.canView(viewer, documentId)) {
            throw missing();
        }
        return new Loaded(document, viewer);
    }

    boolean manages(OfficeDocument document, Viewer viewer) {
        boolean insider = !document.isConfidential() || document.getCreatedBy().equals(viewer.userId());
        return viewer.admin() || (insider && viewer.manages(document.getStorageId()));
    }

    boolean canEdit(OfficeDocument document, Viewer viewer) {
        return document.getStatus().editable() && manages(document, viewer);
    }

    /** Văn thư quản lý kho hoặc người duyệt của văn bản được gắn thêm người sau khi ban hành. */
    boolean canTag(OfficeDocument document, Viewer viewer) {
        return document.getStatus() == Status.ISSUED && (manages(document, viewer)
                || viewer.userId().equals(document.getApproverUserId())
                || participants.findByDocumentIdOrderByCreatedAtAsc(document.getId()).stream().anyMatch(row ->
                        row.getRole() == ParticipantRole.APPROVER && row.getUserId().equals(viewer.userId())));
    }

    static void require(boolean allowed) {
        if (!allowed) {
            throw OfficeException.forbidden("Bạn không có quyền thực hiện thao tác này hoặc trạng thái văn bản đã thay đổi.");
        }
    }

    /** Adds the missing rows and returns only the newly added user ids. */
    Set<String> addParticipants(String documentId, Collection<String> userIds, ParticipantRole role,
                                ParticipantSource source, String actorId) {
        Set<String> existing = participants.findByDocumentIdOrderByCreatedAtAsc(documentId).stream()
                .filter(row -> row.getRole() == role).map(OfficeParticipant::getUserId).collect(Collectors.toSet());
        Set<String> added = new LinkedHashSet<>(userIds);
        added.removeAll(existing);
        List<OfficeParticipant> rows = new ArrayList<>();
        for (String userId : added) {
            OfficeParticipant row = new OfficeParticipant();
            row.setDocumentId(documentId);
            row.setUserId(userId);
            row.setRole(role);
            row.setSource(source);
            row.setAddedBy(actorId);
            row.setCreatedAt(LocalDateTime.now());
            rows.add(row);
        }
        participants.saveAll(rows);
        return added;
    }

    private Viewer requireVisible(User user, String documentId) {
        Viewer viewer = access.viewer(user);
        // 404 instead of 403: do not reveal that a document exists.
        if (!queries.canView(viewer, documentId)) {
            throw missing();
        }
        return viewer;
    }

    static OfficeException missing() {
        return OfficeException.notFound("Không tìm thấy văn bản hoặc bạn không có quyền xem.");
    }
}
