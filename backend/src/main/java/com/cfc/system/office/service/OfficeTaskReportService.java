package com.cfc.system.office.service;

import com.cfc.system.account.entity.User;
import com.cfc.system.office.api.OfficeConfigDtos.Person;
import com.cfc.system.office.api.OfficeDocumentDtos;
import com.cfc.system.office.api.OfficeDocumentDtos.PageResult;
import com.cfc.system.office.api.OfficeTaskReportDtos.TaskReportRow;
import com.cfc.system.office.entity.OfficeCatalog;
import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.entity.OfficeTask;
import com.cfc.system.office.repository.OfficeCatalogRepository;
import com.cfc.system.office.service.OfficeAccess.Viewer;
import com.cfc.system.office.service.OfficeDocumentQueries.DocumentTaskRow;
import com.cfc.system.office.service.OfficeDocumentQueries.TaskFilter;
import com.cfc.system.office.service.OfficeDocumentQueries.TaskResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** One row per visible document (OfficeDocumentQueries.searchTasks), scoped by the same visibility rule as every other list. */
@Service
@RequiredArgsConstructor
public class OfficeTaskReportService {

    private final OfficeAccess access;
    private final OfficeDocumentQueries queries;
    private final OfficeDirectory directory;
    private final OfficeCatalogRepository catalogs;

    @Transactional(readOnly = true)
    public PageResult<TaskReportRow> report(User user, Integer year, Integer month, String departmentId,
                                            String assigneeUserId, int page, int size) {
        Viewer viewer = access.viewer(user);
        TaskResult result = queries.searchTasks(viewer,
                new TaskFilter(year, month, departmentId, assigneeUserId), page, size);
        List<DocumentTaskRow> rows = result.content();
        Map<String, OfficeCatalog> departments = catalogs
                .findAllById(rows.stream().map(row -> row.task() == null ? null : row.task().getDepartmentId())
                        .filter(Objects::nonNull).distinct().toList())
                .stream().collect(Collectors.toMap(OfficeCatalog::getId, Function.identity()));
        Set<String> personIds = new HashSet<>();
        rows.forEach(row -> { if (row.task() != null) personIds.add(row.task().getAssigneeUserId()); });
        Map<String, Person> people = directory.byIds(personIds);
        List<TaskReportRow> content = rows.stream().map(row -> {
            OfficeDocument document = row.document();
            OfficeTask task = row.task();
            OfficeCatalog department = task == null ? null : departments.get(task.getDepartmentId());
            return new TaskReportRow(task == null ? null : task.getId(), document.getId(), document.getTitle(),
                    document.getDocumentNumber(), task == null ? null : task.getTitle(),
                    task == null ? null : people.get(task.getAssigneeUserId()),
                    task == null ? null : task.getPriority(), task == null ? null : task.getDepartmentId(),
                    department == null ? null : department.getName(), task == null ? null : task.getStartDate(),
                    task == null ? null : task.getDueDate(), task == null ? 0 : task.getProgressPercent(),
                    task == null ? "UNASSIGNED" : OfficeDocumentDtos.deriveTaskStatus(task.getProgressPercent()),
                    task == null ? null : task.getNote());
        }).toList();
        return new PageResult<>(content, page, size, result.total());
    }
}
