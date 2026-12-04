package com.cfc.system.office.service;

import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.entity.OfficeTask;
import com.cfc.system.office.entity.OfficeTypes.Kind;
import com.cfc.system.office.entity.OfficeTypes.ParticipantRole;
import com.cfc.system.office.entity.OfficeTypes.Status;
import com.cfc.system.office.service.OfficeAccess.Viewer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The only place that decides who may see a document. Listing and opening one document share the
 * same predicate, so a document can never be opened by someone who would not find it in the list.
 */
@Component
@RequiredArgsConstructor
public class OfficeDocumentQueries {

    public enum Queue { ALL, AWAITING_ME, RECEIVED, FOLLOWING, CREATED_BY_ME, FAVORITES, EXPIRED, ARCHIVED, TRASH }

    public record Filter(Queue queue, Set<String> storageIds, Kind kind, Status status, String typeId,
                         String groupId, String senderGroupId, String keyword, LocalDate from, LocalDate to) {
        static Filter none() {
            return new Filter(Queue.ALL, null, null, null, null, null, null, null, null, null);
        }
    }

    public record Result(List<OfficeDocument> content, long total) {
    }

    private static final String ACTIVE_DELEGATION = "exists (select 1 from OfficeDelegation g"
            + " where g.delegateUserId = :me and g.delegatorUserId = d.approverUserId and g.revokedAt is null"
            + " and g.startDate <= :today and g.endDate >= :today)";
    private static final String DECIDES_FOR = "(d.approverUserId = :me or " + ACTIVE_DELEGATION + ")";
    private static final String MAY_DECIDE = "d.status = :pending and " + DECIDES_FOR;

    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    public Result search(Viewer viewer, Filter filter, int page, int size) {
        Map<String, Object> parameters = new HashMap<>();
        String where = where(viewer, filter, parameters);
        long total = bind(entityManager.createQuery("select count(d) from OfficeDocument d" + where, Long.class),
                parameters).getSingleResult();
        List<OfficeDocument> content = total == 0 ? List.of() : bind(entityManager.createQuery(
                "select d from OfficeDocument d" + where + " order by d.createdAt desc, d.id", OfficeDocument.class),
                parameters).setFirstResult(page * size).setMaxResults(size).getResultList();
        return new Result(content, total);
    }

    /**
     * Permission only, independent of queue filtering: ADMIN/manager can still open an archived or
     * trashed document (to restore it) even though those are excluded from every list queue below.
     */
    @Transactional(readOnly = true)
    public boolean canView(Viewer viewer, String documentId) {
        Map<String, Object> parameters = new HashMap<>();
        String where = " where " + visible(viewer, parameters) + " and d.id = :documentId";
        parameters.put("documentId", documentId);
        return bind(entityManager.createQuery("select count(d) from OfficeDocument d" + where, Long.class), parameters)
                .getSingleResult() > 0;
    }

    public record TaskFilter(Integer year, Integer month, String departmentId, String assigneeUserId) {
    }

    /** task is null when the document has not been assigned a "Công việc" yet. */
    public record DocumentTaskRow(OfficeDocument document, OfficeTask task) {
    }

    public record TaskResult(List<DocumentTaskRow> content, long total) {
    }

    /**
     * Cross-document task report (OfficeTaskReportService): reuses {@link #visible} so the report can
     * never surface a document the viewer could not already open from the regular queues. One row per
     * visible document (left join), so a document with no task yet still appears with blank columns
     * instead of being hidden until someone "Giao việc" on it.
     */
    @Transactional(readOnly = true)
    public TaskResult searchTasks(Viewer viewer, TaskFilter filter, int page, int size) {
        Map<String, Object> parameters = new HashMap<>();
        String where = taskWhere(viewer, filter, parameters);
        long total = bind(entityManager.createQuery(
                "select count(d) from OfficeDocument d left join OfficeTask t on t.documentId = d.id where " + where,
                Long.class), parameters).getSingleResult();
        List<Object[]> rows = total == 0 ? List.of() : bind(entityManager.createQuery(
                "select d, t from OfficeDocument d left join OfficeTask t on t.documentId = d.id where " + where
                        + " order by d.createdAt desc, d.id, t.dueDate asc", Object[].class),
                parameters).setFirstResult(page * size).setMaxResults(size).getResultList();
        List<DocumentTaskRow> content = rows.stream()
                .map(row -> new DocumentTaskRow((OfficeDocument) row[0], (OfficeTask) row[1]))
                .toList();
        return new TaskResult(content, total);
    }

    private String taskWhere(Viewer viewer, TaskFilter filter, Map<String, Object> parameters) {
        StringBuilder where = new StringBuilder(visible(viewer, parameters)).append(" and d.deletedAt is null");
        if (filter.departmentId() != null && !filter.departmentId().isBlank()) {
            append(where, parameters, " and t.departmentId = :taskDepartmentId", "taskDepartmentId", filter.departmentId());
        }
        if (filter.assigneeUserId() != null && !filter.assigneeUserId().isBlank()) {
            append(where, parameters, " and t.assigneeUserId = :taskAssigneeUserId", "taskAssigneeUserId",
                    filter.assigneeUserId());
        }
        if (filter.year() != null && filter.month() != null) {
            YearMonth month = YearMonth.of(filter.year(), filter.month());
            parameters.put("taskMonthStart", month.atDay(1));
            parameters.put("taskMonthEnd", month.atEndOfMonth());
            parameters.put("taskMonthStartDt", LocalDateTime.of(month.atDay(1), LocalTime.MIN));
            parameters.put("taskMonthEndDt", LocalDateTime.of(month.atEndOfMonth(), LocalTime.MAX));
            // A task without dates is always-active; a document with no task yet falls back to the
            // same issueDate/expiryDate/createdAt precedence the calendar view uses in where() above.
            where.append(" and ((t.id is not null and (t.startDate is null or t.startDate <= :taskMonthEnd)")
                    .append(" and (t.dueDate is null or t.dueDate >= :taskMonthStart))")
                    .append(" or (t.id is null and ((d.issueDate between :taskMonthStart and :taskMonthEnd)")
                    .append(" or (d.issueDate is null and d.expiryDate between :taskMonthStart and :taskMonthEnd)")
                    .append(" or (d.issueDate is null and d.expiryDate is null and d.createdAt between :taskMonthStartDt and :taskMonthEndDt))))");
        }
        return where.toString();
    }

    /** The assigned approver, or a delegate whose delegation is active today. */
    @Transactional(readOnly = true)
    public boolean mayDecide(Viewer viewer, String documentId) {
        return entityManager.createQuery("select count(d) from OfficeDocument d where d.id = :documentId and "
                        + MAY_DECIDE, Long.class)
                .setParameter("documentId", documentId).setParameter("me", viewer.userId())
                .setParameter("today", viewer.today()).setParameter("pending", Status.PENDING_APPROVAL)
                .getSingleResult() > 0;
    }

    /** Same person check without the status, to tell a late decider that someone else was faster. */
    @Transactional(readOnly = true)
    public boolean decidesFor(Viewer viewer, String documentId) {
        return entityManager.createQuery("select count(d) from OfficeDocument d where d.id = :documentId and "
                        + DECIDES_FOR, Long.class)
                .setParameter("documentId", documentId).setParameter("me", viewer.userId())
                .setParameter("today", viewer.today()).getSingleResult() > 0;
    }

    private String where(Viewer viewer, Filter filter, Map<String, Object> parameters) {
        StringBuilder where = new StringBuilder(" where ").append(visible(viewer, parameters));
        appendQueue(filter.queue(), viewer, where, parameters);
        if (filter.storageIds() != null) {
            append(where, parameters, " and d.storageId in :storageIds", "storageIds", filter.storageIds());
        }
        if (filter.kind() != null) {
            append(where, parameters, " and d.kind = :kind", "kind", filter.kind());
        }
        if (filter.status() != null) {
            append(where, parameters, " and d.status = :status", "status", filter.status());
        }
        if (filter.typeId() != null && !filter.typeId().isBlank()) {
            append(where, parameters, " and d.typeId = :typeId", "typeId", filter.typeId());
        }
        if (filter.groupId() != null && !filter.groupId().isBlank()) {
            append(where, parameters, " and d.groupId = :groupId", "groupId", filter.groupId());
        }
        if (filter.senderGroupId() != null && !filter.senderGroupId().isBlank()) {
            append(where, parameters, " and d.senderGroupId = :senderGroupId", "senderGroupId", filter.senderGroupId());
        }
        if (filter.keyword() != null && !filter.keyword().isBlank()) {
            append(where, parameters, " and (lower(d.title) like :q escape '!' or lower(d.documentNumber) like :q escape '!'"
                            + " or lower(d.senderUnit) like :q escape '!')",
                    "q", "%" + OfficeDirectory.escapeLike(filter.keyword().trim().toLowerCase()) + "%");
        }
        if (filter.from() != null && filter.to() != null) {
            // Calendar display date: issueDate, else expiryDate, else the day it was created.
            where.append(" and ((d.issueDate between :calFrom and :calTo)"
                    + " or (d.issueDate is null and d.expiryDate between :calFrom and :calTo)"
                    + " or (d.issueDate is null and d.expiryDate is null and d.createdAt between :calFromDt and :calToDt))");
            parameters.put("calFrom", filter.from());
            parameters.put("calTo", filter.to());
            parameters.put("calFromDt", LocalDateTime.of(filter.from(), LocalTime.MIN));
            parameters.put("calToDt", LocalDateTime.of(filter.to(), LocalTime.MAX));
        }
        return where.toString();
    }

    private static String visible(Viewer viewer, Map<String, Object> parameters) {
        if (viewer.admin()) {
            return "1 = 1";
        }
        me(viewer, parameters);
        pending(viewer, parameters);
        parameters.put("published", List.of(Status.ISSUED, Status.REVOKED));
        // Người nhận/theo dõi chỉ thấy sau khi ban hành; người soạn và người duyệt thấy từ đầu.
        parameters.put("insiderRoles", List.of(ParticipantRole.DRAFTER, ParticipantRole.APPROVER));
        StringBuilder rule = new StringBuilder("(exists (select 1 from OfficeParticipant p where p.documentId = d.id"
                + " and p.userId = :me and (p.role in :insiderRoles or d.status in :published)) or (" + MAY_DECIDE + ")");
        if (!viewer.visibleStorageIds().isEmpty()) {
            append(rule, parameters, " or (d.confidential = false and d.status in :published and d.storageId in :visibleIds)",
                    "visibleIds", viewer.visibleStorageIds());
        }
        if (viewer.clerk() && !viewer.managedStorageIds().isEmpty()) {
            append(rule, parameters, " or (d.confidential = false and d.storageId in :managedIds)",
                    "managedIds", viewer.managedStorageIds());
        }
        String base = rule.append(")").toString();
        if (viewer.blockedGroupIds().isEmpty()) {
            return base;
        }
        parameters.put("blockedGroupIds", viewer.blockedGroupIds());
        return base + " and (d.groupId is null or d.groupId not in :blockedGroupIds)";
    }

    /**
     * ARCHIVED/TRASH are their own dedicated queues; every other queue (including the default ALL
     * list) excludes archived and soft-deleted documents. canView() above does not go through this
     * method, so opening/restoring an archived or trashed document directly still works.
     */
    private static void appendQueue(Queue queue, Viewer viewer, StringBuilder where, Map<String, Object> parameters) {
        if (queue == Queue.ARCHIVED) {
            where.append(" and d.archived = true and d.deletedAt is null");
            return;
        }
        if (queue == Queue.TRASH) {
            where.append(" and d.deletedAt is not null");
            return;
        }
        where.append(" and d.archived = false and d.deletedAt is null");
        if (queue == null || queue == Queue.ALL) {
            return;
        }
        me(viewer, parameters);
        switch (queue) {
            case AWAITING_ME -> {
                pending(viewer, parameters);
                where.append(" and ").append(MAY_DECIDE);
            }
            case RECEIVED -> participantQueue(where, parameters,
                    List.of(ParticipantRole.RECIPIENT, ParticipantRole.ASSIGNEE));
            case FOLLOWING -> participantQueue(where, parameters, List.of(ParticipantRole.FOLLOWER));
            case CREATED_BY_ME -> where.append(" and d.createdBy = :me");
            case FAVORITES -> where.append(" and exists (select 1 from OfficeFavorite f"
                    + " where f.documentId = d.id and f.userId = :me)");
            case EXPIRED -> {
                parameters.put("issued", Status.ISSUED);
                parameters.put("today", viewer.today());
                where.append(" and d.status = :issued and d.expiryDate is not null and d.expiryDate < :today");
            }
            default -> throw new IllegalArgumentException("Unsupported queue");
        }
    }

    private static void participantQueue(StringBuilder where, Map<String, Object> parameters,
                                         List<ParticipantRole> roles) {
        append(where, parameters, " and exists (select 1 from OfficeParticipant q where q.documentId = d.id"
                + " and q.userId = :me and q.role in :queueRoles)", "queueRoles", roles);
    }

    private static void me(Viewer viewer, Map<String, Object> parameters) {
        parameters.put("me", viewer.userId());
    }

    private static void pending(Viewer viewer, Map<String, Object> parameters) {
        parameters.put("pending", Status.PENDING_APPROVAL);
        parameters.put("today", viewer.today());
    }

    private static void append(StringBuilder target, Map<String, Object> parameters, String condition, String name,
                               Object value) {
        target.append(condition);
        parameters.put(name, value);
    }

    private static <T> TypedQuery<T> bind(TypedQuery<T> query, Map<String, Object> parameters) {
        parameters.forEach(query::setParameter);
        return query;
    }
}
