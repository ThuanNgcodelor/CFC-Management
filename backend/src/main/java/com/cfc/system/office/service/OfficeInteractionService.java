package com.cfc.system.office.service;

import com.cfc.system.account.entity.User;
import com.cfc.system.notification.enums.NotificationType;
import com.cfc.system.office.api.OfficeConfigDtos.Person;
import com.cfc.system.office.api.OfficeDocumentDtos.CommentRequest;
import com.cfc.system.office.api.OfficeDocumentDtos.CommentResponse;
import com.cfc.system.office.api.OfficeDocumentDtos.PageResult;
import com.cfc.system.office.api.OfficeDocumentDtos.TaskRequest;
import com.cfc.system.office.api.OfficeDocumentDtos.TaskUpdateRequest;
import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.entity.OfficeCatalog;
import com.cfc.system.office.entity.OfficeComment;
import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.entity.OfficeTask;
import com.cfc.system.office.entity.OfficeTypes.CatalogCategory;
import com.cfc.system.office.entity.OfficeTypes.EntityType;
import com.cfc.system.office.entity.OfficeTypes.ParticipantRole;
import com.cfc.system.office.entity.OfficeTypes.ParticipantSource;
import com.cfc.system.office.repository.OfficeCommentRepository;
import com.cfc.system.office.repository.OfficeTaskRepository;
import com.cfc.system.account.repository.UserRepository;
import com.cfc.system.office.service.OfficeAccess.Viewer;
import com.cfc.system.office.service.OfficeDocumentGuard.Loaded;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OfficeInteractionService {

    private static final int MAX_TASKS = 100;

    private final OfficeDocumentGuard guard;
    private final OfficeDocumentQueries queries;
    private final OfficeAccess access;
    private final OfficeDirectory directory;
    private final OfficeHistory history;
    private final OfficeNotifier notifier;
    private final OfficeCommentRepository comments;
    private final OfficeTaskRepository tasks;
    private final UserRepository users;
    private final OfficeConfigService config;

    @Transactional(readOnly = true)
    public PageResult<CommentResponse> comments(User user, String documentId, int page, int size) {
        guard.view(user, documentId);
        Page<OfficeComment> rows = comments.findByDocumentIdOrderByCreatedAtDesc(documentId, PageRequest.of(page, size));
        Map<String, Person> people = directory.byIds(rows.stream().map(OfficeComment::getAuthorUserId).toList());
        return new PageResult<>(rows.stream().map(row -> new CommentResponse(row.getId(),
                people.get(row.getAuthorUserId()), row.getBody(), row.getCreatedAt())).toList(),
                page, size, rows.getTotalElements());
    }

    @Transactional
    public void comment(User user, String documentId, CommentRequest request) {
        Loaded loaded = guard.view(user, documentId);
        requireCanView(documentId, request.mentions());
        OfficeComment comment = new OfficeComment();
        comment.setDocumentId(documentId);
        comment.setAuthorUserId(loaded.viewer().userId());
        comment.setBody(request.body().trim());
        comment.setCreatedAt(LocalDateTime.now());
        comment = comments.save(comment);
        notifier.document(request.mentions(), loaded.viewer().userId(), NotificationType.OFFICE_MENTIONED,
                "Bạn được nhắc trong thảo luận", loaded.document(), comment.getBody(), comment.getId(), false);
    }

    @Transactional
    public void createTask(User user, String documentId, TaskRequest request) {
        Loaded loaded = guard.lock(user, documentId);
        OfficeDocument document = loaded.document();
        Viewer viewer = loaded.viewer();
        OfficeDocumentGuard.require(guard.canTag(document, viewer));
        if (tasks.countByDocumentId(documentId) >= MAX_TASKS) {
            throw OfficeException.badRequest("Mỗi văn bản tối đa " + MAX_TASKS + " công việc.");
        }
        directory.requireOfficeUsers(List.of(request.assigneeUserId()));
        OfficeCatalog department = null;
        if (request.departmentId() != null) {
            department = config.requireCatalog(request.departmentId(), CatalogCategory.DEPARTMENT_IN_CHARGE);
            if (!department.isActive()) {
                throw OfficeException.badRequest("Phòng ban phụ trách đã ngưng sử dụng.");
            }
        }
        OfficeTask task = new OfficeTask();
        task.setDocumentId(documentId);
        task.setTitle(request.title().trim());
        task.setAssigneeUserId(request.assigneeUserId());
        task.setDueDate(request.dueDate());
        task.setPriority(request.priority());
        task.setDepartmentId(department == null ? null : department.getId());
        task.setStartDate(request.startDate());
        task.setProgressPercent(request.effectiveProgressPercent());
        task.setNote(blankToNull(request.note()));
        task.setDone(request.effectiveProgressPercent() >= 100);
        task.setDoneAt(task.isDone() ? LocalDateTime.now() : null);
        task.setCreatedBy(viewer.userId());
        task.setCreatedAt(LocalDateTime.now());
        task = tasks.save(task);
        guard.addParticipants(documentId, List.of(request.assigneeUserId()), ParticipantRole.ASSIGNEE,
                ParticipantSource.TASK, viewer.userId());
        if (department != null && department.getHeadUserId() != null) {
            // Trưởng phòng theo dõi mọi công văn giao cho phòng mình — không cần thêm code thông báo
            // riêng, vì FOLLOWER đã nằm trong mọi broadcast (ban hành/thu hồi/nhắc hạn) sẵn có.
            guard.addParticipants(documentId, List.of(department.getHeadUserId()), ParticipantRole.FOLLOWER,
                    ParticipantSource.TASK, viewer.userId());
        }
        history.record(EntityType.DOCUMENT, documentId, "TASK_CREATED", viewer.userId(), null, task.getTitle());
        notifier.document(List.of(request.assigneeUserId()), viewer.userId(), NotificationType.OFFICE_TASK_ASSIGNED,
                "Bạn được giao công việc", document, task.getTitle(), task.getId(), document.isNotifyEmail());
    }

    @Transactional
    public void updateTask(User user, String documentId, String taskId, TaskUpdateRequest request) {
        Loaded loaded = guard.view(user, documentId);
        OfficeTask task = tasks.findById(taskId).filter(row -> row.getDocumentId().equals(documentId))
                .orElseThrow(() -> OfficeException.notFound("Không tìm thấy công việc."));
        OfficeDocumentGuard.require(canToggle(task, loaded.viewer(), guard.manages(loaded.document(), loaded.viewer())));
        OfficeConfigService.requireVersion(task.getRowVersion(), request.rowVersion());
        task.setPriority(request.priority());
        task.setStartDate(request.startDate());
        task.setDueDate(request.dueDate());
        task.setProgressPercent(request.progressPercent());
        task.setNote(blankToNull(request.note()));
        if (request.progressPercent() >= 100 && !task.isDone()) {
            task.setDone(true);
            task.setDoneAt(LocalDateTime.now());
        }
        history.record(EntityType.DOCUMENT, documentId, "TASK_UPDATED", loaded.viewer().userId(), null, task.getTitle());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Transactional
    public void setTaskDone(User user, String documentId, String taskId, boolean done) {
        Loaded loaded = guard.view(user, documentId);
        OfficeTask task = tasks.findById(taskId).filter(row -> row.getDocumentId().equals(documentId))
                .orElseThrow(() -> OfficeException.notFound("Không tìm thấy công việc."));
        OfficeDocumentGuard.require(canToggle(task, loaded.viewer(), guard.manages(loaded.document(), loaded.viewer())));
        if (task.isDone() != done) {
            task.setDone(done);
            task.setDoneAt(done ? LocalDateTime.now() : null);
            history.record(EntityType.DOCUMENT, documentId, done ? "TASK_DONE" : "TASK_REOPENED",
                    loaded.viewer().userId(), null, task.getTitle());
        }
    }

    static boolean canToggle(OfficeTask task, Viewer viewer, boolean manages) {
        return manages || task.getAssigneeUserId().equals(viewer.userId())
                || task.getCreatedBy().equals(viewer.userId());
    }

    /** Thảo luận không mở thêm quyền xem: muốn nhắc người mới thì phải thêm làm người nhận trước. */
    private void requireCanView(String documentId, List<String> userIds) {
        directory.requireOfficeUsers(userIds);
        boolean allVisible = users.findAllById(userIds).stream()
                .allMatch(user -> queries.canView(access.viewer(user), documentId));
        if (!allVisible) {
            throw OfficeException.badRequest("Có người chưa được xem văn bản này. Hãy thêm họ làm người nhận trước khi nhắc tên.");
        }
    }
}
