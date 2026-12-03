package com.cfc.system.office.entity;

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
    // Managed "Gửi bởi" tag (OfficeCatalog SENDER_GROUP); senderUnit/senderDepartment stay free text
    // for senders outside the managed list.
    private String senderGroupId;
    private String title;
    // Null unless the type's numbering template consumed a book slot (opt-in per type, default off).
    private String bookId;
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
    // "Cất giữ": a flag layered on top of status, not a status itself (see OfficeTypes.Status).
    private boolean archived;
    private LocalDateTime archivedAt;
    private String archivedBy;
    // "Đã tạm xóa": soft delete. An ISSUED/REVOKED document is only ever soft-deleted, never purged.
    private LocalDateTime deletedAt;
    private String deletedBy;
    // Idempotency for OfficeExpiryReminderService: each set once per document/stage so the daily
    // scheduled job never re-notifies.
    private LocalDateTime expiryWarnedAt;
    private LocalDateTime expiryOverdueNotifiedAt;
    @Version
    private long rowVersion;
}
