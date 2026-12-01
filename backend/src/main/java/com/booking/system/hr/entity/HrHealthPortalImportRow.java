package com.booking.system.hr.entity;

import com.booking.system.hr.enums.HrHealthPortalEmailStatus;
import com.booking.system.hr.enums.HrHealthPortalMatchStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(
        name = "hr_health_portal_rows",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_hr_health_portal_row_number",
                columnNames = {"batch_id", "source_row_number"}
        ),
        indexes = @Index(name = "idx_hr_health_portal_row_employee_code", columnList = "employee_code")
)
public class HrHealthPortalImportRow extends HrBaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "batch_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_hr_health_portal_row_batch")
    )
    private HrHealthPortalImportBatch batch;

    @Column(name = "source_row_number", nullable = false)
    private int rowNumber;

    @Column(name = "employee_code", length = 32)
    private String employeeCode;

    @Column(name = "full_name_in_file")
    private String fullNameInFile;

    @Column(name = "department_in_file")
    private String departmentInFile;

    @Column(name = "username")
    private String username;

    @Column(name = "web_url", length = 500)
    private String webUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 32)
    private HrHealthPortalMatchStatus matchStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id", foreignKey = @ForeignKey(name = "fk_hr_health_portal_row_employee"))
    private HrEmployee employee;

    @Column(name = "resolved_email", length = 320)
    private String resolvedEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "email_status", nullable = false, length = 16)
    private HrHealthPortalEmailStatus emailStatus = HrHealthPortalEmailStatus.PENDING;

    @Column(name = "email_error", length = 1000)
    private String emailError;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;
}
