-- Per-application access granted by ADMIN (Home launcher). HR access stays in users.role.
-- users is created by Hibernate after Flyway on a fresh database, so no FK to users here.
CREATE TABLE plt_user_app_permissions (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    user_id VARCHAR(255) NOT NULL,
    permission VARCHAR(64) NOT NULL,
    granted_by VARCHAR(255),
    granted_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_plt_user_app_permission UNIQUE (user_id, permission)
);

CREATE INDEX idx_plt_user_app_permission_perm ON plt_user_app_permissions (permission);

-- Append-only log: who granted/revoked what for whom, and when.
CREATE TABLE plt_permission_audit_events (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    actor_user_id VARCHAR(255) NOT NULL,
    target_user_id VARCHAR(255) NOT NULL,
    action VARCHAR(32) NOT NULL,
    detail VARCHAR(255),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

CREATE INDEX idx_plt_permission_audit_created ON plt_permission_audit_events (created_at);
CREATE INDEX idx_plt_permission_audit_target ON plt_permission_audit_events (target_user_id, created_at);
