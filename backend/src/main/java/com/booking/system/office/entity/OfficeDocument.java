package com.booking.system.office.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "ofc_documents")
public class OfficeDocument {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    @Enumerated(EnumType.STRING)
    private OfficeTypes.Kind kind;
    private String typeId;
    private String storageId;
    private String groupId;
    private String title;
    private String documentNumber;
    private String senderUnit;
    private String senderDepartment;
    private LocalDate senderDate;
    private String senderPhone;
    private String senderEmail;
    private String senderAddress;
    private String sourceNumber;
    private String note;
    private String content;
    private LocalDate issueDate;
    private LocalDate effectiveDate;
    private LocalDate expiryDate;
    private boolean urgent;
    private boolean confidential;
    private boolean notifyEmail;
    @Enumerated(EnumType.STRING)
    private OfficeTypes.Status status;
    private String approverUserId;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @Version
    private long rowVersion;
}
