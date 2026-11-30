package com.booking.system.account.entity;

import com.booking.system.account.enums.AppPermission;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/** One granted permission. The table is owned by Flyway (V41), not by Hibernate ddl-auto. */
@Getter
@NoArgsConstructor
@Entity
@Table(name = "plt_user_app_permissions")
public class UserAppPermission {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 64)
    private AppPermission permission;

    @Column(name = "granted_by")
    private String grantedBy;

    @Column(name = "granted_at", nullable = false)
    private LocalDateTime grantedAt;

    public UserAppPermission(String userId, AppPermission permission, String grantedBy, LocalDateTime grantedAt) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.permission = permission;
        this.grantedBy = grantedBy;
        this.grantedAt = grantedAt;
    }
}
