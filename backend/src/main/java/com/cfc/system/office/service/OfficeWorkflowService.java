package com.cfc.system.office.service;

import com.cfc.system.account.entity.User;
import com.cfc.system.notification.enums.NotificationType;
import com.cfc.system.office.api.OfficeDocumentDtos.DecisionRequest;
import com.cfc.system.office.api.OfficeDocumentDtos.ParticipantsRequest;
import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.entity.OfficeComment;
import com.cfc.system.office.entity.OfficeDelegation;
import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.entity.OfficeParticipant;
import com.cfc.system.office.entity.OfficeTypes.EntityType;
import com.cfc.system.office.entity.OfficeTypes.ParticipantRole;
import com.cfc.system.office.entity.OfficeTypes.ParticipantSource;
import com.cfc.system.office.entity.OfficeTypes.Status;
import com.cfc.system.office.repository.OfficeCommentRepository;
import com.cfc.system.office.repository.OfficeDelegationRepository;
import com.cfc.system.office.repository.OfficeDocumentRepository;
import com.cfc.system.office.repository.OfficeParticipantRepository;
import com.cfc.system.office.service.OfficeAccess.Viewer;
import com.cfc.system.office.service.OfficeDocumentGuard.Loaded;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.cfc.system.office.service.OfficeConfigService.blankToNull;

/** DRAFT → PENDING_APPROVAL → ISSUED → REVOKED; REJECTED goes back to editing. */
@Service
@RequiredArgsConstructor
public class OfficeWorkflowService {

    private final OfficeDocumentGuard guard;
    private final OfficeDocumentQueries queries;
    private final OfficeConfigService config;
    private final OfficeDirectory directory;
    private final OfficeHistory history;
    private final OfficeNotifier notifier;
    private final OfficeDocumentRepository documents;
    private final OfficeParticipantRepository participants;
    private final OfficeCommentRepository comments;
    private final OfficeDelegationRepository delegations;

    @Transactional
    public void submit(User user, String id, long rowVersion) {
        Loaded loaded = guard.lock(user, id);
        OfficeDocument document = loaded.document();
        Viewer viewer = loaded.viewer();
        requireFresh(document, rowVersion, document.getStatus().editable());
        OfficeDocumentGuard.require(guard.canEdit(document, viewer));
        document.setApproverUserId(resolveApprover(document, viewer));
        replaceApprover(document, viewer);
        changeStatus(document, Status.PENDING_APPROVAL);
        String eventId = record(document, "SUBMITTED", viewer, null, null);
        Set<String> recipients = activeDelegates(document.getApproverUserId(), viewer);
        recipients.add(document.getApproverUserId());
        notifier.document(recipients, viewer.userId(), NotificationType.OFFICE_APPROVAL_REQUESTED,
                document.isUrgent() ? "[KHẨN] Văn bản chờ bạn duyệt" : "Văn bản chờ bạn duyệt", document, null,
                eventId, true);
    }

    @Transactional
    public void withdraw(User user, String id, long rowVersion) {
        Loaded loaded = guard.lock(user, id);
        OfficeDocument document = loaded.document();
        requireFresh(document, rowVersion, document.getStatus() == Status.PENDING_APPROVAL);
        OfficeDocumentGuard.require(guard.manages(document, loaded.viewer()));
        changeStatus(document, Status.DRAFT);
        record(document, "WITHDRAWN", loaded.viewer(), null, null);
    }

    @Transactional
    public void approve(User user, String id, DecisionRequest request) {
        Loaded loaded = decidable(user, id, request);
        OfficeDocument document = loaded.document();
        Viewer viewer = loaded.viewer();
        changeStatus(document, Status.ISSUED);
        if (document.getIssueDate() == null) {
            document.setIssueDate(viewer.today());
        }
        // Ý kiến duyệt chỉ là bình luận hiển thị trong thảo luận; việc gắn người nhận/theo dõi do
        // người soạn chọn khi tạo văn bản hoặc văn thư gắn thêm sau khi ban hành (mentionUserIds bị bỏ qua).
        String comment = blankToNull(request.comment());
        String eventId = record(document, "APPROVED", viewer, behalfOf(document, viewer), comment);
        if (comment != null) {
            OfficeComment opinion = new OfficeComment();
            opinion.setDocumentId(id);
            opinion.setAuthorUserId(viewer.userId());
            opinion.setBody(comment);
            opinion.setCreatedAt(LocalDateTime.now());
            comments.save(opinion);
        }

        notifier.document(List.of(document.getCreatedBy()), viewer.userId(), NotificationType.OFFICE_APPROVED,
                "Văn bản đã được duyệt", document, comment, eventId, document.isNotifyEmail());
        Set<String> audience = audience(id);
        audience.remove(document.getCreatedBy());
        notifier.document(audience, viewer.userId(), NotificationType.OFFICE_ISSUED, "Văn bản mới được ban hành",
                document, comment, eventId, document.isNotifyEmail());
    }

    @Transactional
    public void reject(User user, String id, DecisionRequest request) {
        String reason = requireReason(request);
        Loaded loaded = decidable(user, id, request);
        OfficeDocument document = loaded.document();
        Viewer viewer = loaded.viewer();
        changeStatus(document, Status.REJECTED);
        String eventId = record(document, "REJECTED", viewer, behalfOf(document, viewer), reason);
        notifier.document(List.of(document.getCreatedBy()), viewer.userId(), NotificationType.OFFICE_REJECTED,
                "Văn bản bị từ chối", document, reason, eventId, document.isNotifyEmail());
    }

    @Transactional
    public void revoke(User user, String id, DecisionRequest request) {
        String reason = requireReason(request);
        Loaded loaded = guard.lock(user, id);
        OfficeDocument document = loaded.document();
        requireFresh(document, request.rowVersion(), document.getStatus() == Status.ISSUED);
        OfficeDocumentGuard.require(guard.manages(document, loaded.viewer()));
        changeStatus(document, Status.REVOKED);
        String eventId = record(document, "REVOKED", loaded.viewer(), null, reason);
        notifier.document(audience(id), loaded.viewer().userId(), NotificationType.OFFICE_REVOKED,
                "Văn bản đã bị thu hồi", document, reason, eventId, document.isNotifyEmail());
    }

    @Transactional
    public void addPeople(User user, String id, ParticipantsRequest request) {
        if (request.role() != ParticipantRole.RECIPIENT && request.role() != ParticipantRole.FOLLOWER) {
            throw OfficeException.badRequest("Chỉ thêm được người nhận hoặc người theo dõi.");
        }
        Loaded loaded = guard.lock(user, id);
        OfficeDocumentGuard.require(guard.canTag(loaded.document(), loaded.viewer()));
        directory.requireOfficeUsers(request.userIds());
        Set<String> added = guard.addParticipants(id, request.userIds(), request.role(), ParticipantSource.MANUAL,
                loaded.viewer().userId());
        if (added.isEmpty()) {
            return;
        }
        String eventId = record(loaded.document(), "PARTICIPANTS_ADDED", loaded.viewer(), null,
                request.role() == ParticipantRole.RECIPIENT ? "Người nhận: " + added.size() : "Người theo dõi: " + added.size());
        notifier.document(added, loaded.viewer().userId(), NotificationType.OFFICE_PARTICIPANT_ADDED,
                "Bạn được gắn vào văn bản", loaded.document(), null, eventId, loaded.document().isNotifyEmail());
    }

    private Loaded decidable(User user, String id, DecisionRequest request) {
        Loaded loaded = guard.lockForDecision(user, id);
        requireFresh(loaded.document(), request.rowVersion(), loaded.document().getStatus() == Status.PENDING_APPROVAL);
        OfficeDocumentGuard.require(queries.mayDecide(loaded.viewer(), id));
        // Người duyệt thay vẫn xem lại được văn bản mình đã quyết định.
        guard.addParticipants(id, List.of(loaded.viewer().userId()), ParticipantRole.APPROVER,
                ParticipantSource.SYSTEM, loaded.viewer().userId());
        return loaded;
    }

    private String resolveApprover(OfficeDocument document, Viewer viewer) {
        String configured = config.defaultApprover(document.getStorageId(), document.getTypeId()).orElse(null);
        // Người duyệt mặc định là bắt buộc: lựa chọn trên form không thay được.
        String approver = configured == null ? document.getApproverUserId() : configured;
        if (approver == null) {
            throw OfficeException.badRequest("Chưa cấu hình người duyệt mặc định, vui lòng chọn người duyệt.");
        }
        if (configured == null && approver.equals(viewer.userId())) {
            throw OfficeException.badRequest("Bạn không thể tự chọn mình làm người duyệt.");
        }
        directory.requireOfficeUsers(List.of(approver));
        return approver;
    }

    private void replaceApprover(OfficeDocument document, Viewer viewer) {
        List<OfficeParticipant> previous = participants.findByDocumentIdOrderByCreatedAtAsc(document.getId()).stream()
                .filter(row -> row.getRole() == ParticipantRole.APPROVER
                        && !row.getUserId().equals(document.getApproverUserId())).toList();
        participants.deleteAll(previous);
        guard.addParticipants(document.getId(), List.of(document.getApproverUserId()), ParticipantRole.APPROVER,
                ParticipantSource.SYSTEM, viewer.userId());
    }

    private Set<String> activeDelegates(String approverId, Viewer viewer) {
        return delegations.findActiveOverlapping(approverId, viewer.today(), viewer.today()).stream()
                .map(OfficeDelegation::getDelegateUserId).collect(Collectors.toCollection(HashSet::new));
    }

    private Set<String> audience(String documentId) {
        return participants.findByDocumentIdOrderByCreatedAtAsc(documentId).stream()
                .filter(row -> row.getRole() != ParticipantRole.APPROVER && row.getRole() != ParticipantRole.DRAFTER)
                .map(OfficeParticipant::getUserId).collect(Collectors.toCollection(HashSet::new));
    }

    private static String behalfOf(OfficeDocument document, Viewer viewer) {
        return viewer.userId().equals(document.getApproverUserId()) ? null : document.getApproverUserId();
    }

    private String record(OfficeDocument document, String action, Viewer viewer, String onBehalfOf, String detail) {
        return history.record(EntityType.DOCUMENT, document.getId(), action, viewer.userId(), onBehalfOf, detail);
    }

    private void changeStatus(OfficeDocument document, Status status) {
        document.setStatus(status);
        document.setUpdatedAt(LocalDateTime.now());
        documents.saveAndFlush(document);
    }

    private static String requireReason(DecisionRequest request) {
        String reason = blankToNull(request.comment());
        if (reason == null) {
            throw OfficeException.badRequest("Vui lòng nhập lý do.");
        }
        return reason;
    }

    private static void requireFresh(OfficeDocument document, long rowVersion, boolean expectedStatus) {
        if (!expectedStatus) {
            throw OfficeException.conflict("Văn bản đã được xử lý hoặc trạng thái đã thay đổi. Vui lòng tải lại.");
        }
        OfficeConfigService.requireVersion(document.getRowVersion(), rowVersion);
    }
}
