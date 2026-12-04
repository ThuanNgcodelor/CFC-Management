package com.cfc.system.office.api;

import com.cfc.system.office.api.OfficeConfigDtos.Person;
import com.cfc.system.office.entity.OfficeTypes.TaskPriority;

import java.time.LocalDate;

public class OfficeTaskReportDtos {
    private OfficeTaskReportDtos() {
    }

    public record TaskReportRow(String id, String documentId, String documentTitle, String documentNumber,
                                String title, Person assignee, TaskPriority priority, String departmentId,
                                String departmentName, LocalDate startDate, LocalDate dueDate, int progressPercent,
                                String status, String note) {
    }
}
