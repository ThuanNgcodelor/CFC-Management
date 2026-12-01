package com.booking.system.account.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/** Append-only record of who changed whose access, and when. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "plt_permission_audit_events")
public class PermissionAuditEvent {

    public static final String GRANT = "GRANT";
    public static final String REVOKE = "REVOKE";
    public static final String ROLE_CHANGE = "ROLE_CHANGE";
    public static final String STATUS_CHANGE = "STATUS_CHANGE";
    public static final String ACCOUNT_CREATED = "ACCOUNT_CREATED";

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "actor_user_id", nullable = false)
    private String actorUserId;

    @Column(name = "target_user_id", nullable = false)
    private String targetUserId;

    @Column(nullable = false, length = 32)
    private String action;

    @Column(length = 255)
    private String detail;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public PermissionAuditEvent(String actorUserId, String targetUserId, String action, String detail,
                                LocalDateTime createdAt) {
        this.id = UUID.randomUUID().toString();
        this.actorUserId = actorUserId;
        this.targetUserId = targetUserId;
        this.action = action;
        this.detail = detail;
        this.createdAt = createdAt;
    }
}
