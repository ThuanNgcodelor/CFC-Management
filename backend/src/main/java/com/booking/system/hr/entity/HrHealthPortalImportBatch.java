package com.booking.system.hr.entity;

import com.booking.system.hr.enums.HrHealthPortalBatchStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(
        name = "hr_health_portal_batches",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_hr_health_portal_batch_sha",
                columnNames = "file_sha256"
        ),
        indexes = @Index(name = "idx_hr_health_portal_batch_uploaded", columnList = "uploaded_at")
)
public class HrHealthPortalImportBatch extends HrBaseEntity {

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "file_sha256", nullable = false, length = 64, columnDefinition = "char(64)")
    private String fileSha256;

    @Column(name = "uploaded_by", nullable = false, length = 320)
    private String uploadedBy;

    @Column(name = "uploaded_at", nullable = false)
    private LocalDateTime uploadedAt;

    @Column(name = "total_rows", nullable = false)
    private int totalRows;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @Column(name = "sent_count", nullable = false)
    private int sentCount;

    @Column(name = "failed_count", nullable = false)
    private int failedCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private HrHealthPortalBatchStatus status = HrHealthPortalBatchStatus.PREVIEWED;
}
