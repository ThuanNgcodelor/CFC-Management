package com.booking.system.office.entity;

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
    @Version
    private long rowVersion;
}
