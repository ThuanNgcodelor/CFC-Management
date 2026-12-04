package com.cfc.system.office.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "ofc_tasks")
public class OfficeTask {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    private String documentId;
    private String title;
    private String assigneeUserId;
    private LocalDate dueDate;
    private boolean done;
    private LocalDateTime doneAt;
    private String createdBy;
    private LocalDateTime createdAt;
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    private OfficeTypes.TaskPriority priority = OfficeTypes.TaskPriority.MEDIUM;
    // "Phòng ban phụ trách" (OfficeCatalog, category DEPARTMENT_IN_CHARGE); null when not assigned to one.
    private String departmentId;
    private LocalDate startDate;
    // "Tình trạng" is derived from this (0 = chưa bắt đầu, 1-99 = đang thực hiện, 100 = hoàn thành);
    // never stored as a separate column — see OfficeDocumentDtos.deriveTaskStatus.
    private int progressPercent;
    private String note;
    @Version
    private long rowVersion;
}
