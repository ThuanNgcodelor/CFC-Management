-- Office (công văn). All ofc_*/plt_* tables are Flyway-owned. users is created by Hibernate
-- after Flyway on a fresh database, so user ids carry no foreign key.
CREATE TABLE plt_files (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    sha256 CHAR(64) NOT NULL,
    size_bytes BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(128) NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL
);
CREATE INDEX idx_plt_files_sha ON plt_files (sha256);

-- Written in the same transaction as the business change, delivered by a scheduled dispatcher.
CREATE TABLE plt_notification_outbox (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    recipient_id VARCHAR(255) NOT NULL,
    sender_id VARCHAR(255),
    notification_type VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    message VARCHAR(500) NOT NULL,
    target_url VARCHAR(255) NOT NULL,
    source_type VARCHAR(64) NOT NULL,
    source_id VARCHAR(255) NOT NULL,
    send_email BOOLEAN NOT NULL,
    status VARCHAR(16) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL
);
CREATE INDEX idx_plt_outbox_due ON plt_notification_outbox (status, next_attempt_at);

CREATE TABLE ofc_storages (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    parent_id VARCHAR(36),
    name VARCHAR(160) NOT NULL,
    active BOOLEAN NOT NULL,
    row_version BIGINT NOT NULL,
    CONSTRAINT fk_ofc_storage_parent FOREIGN KEY (parent_id) REFERENCES ofc_storages (id)
);
CREATE TABLE ofc_storage_members (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    storage_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    access_level VARCHAR(16) NOT NULL,
    CONSTRAINT uk_ofc_storage_member UNIQUE (storage_id, user_id),
    CONSTRAINT fk_ofc_member_storage FOREIGN KEY (storage_id) REFERENCES ofc_storages (id)
);
CREATE INDEX idx_ofc_member_user ON ofc_storage_members (user_id);
-- category: DOCUMENT_TYPE (loại văn bản) or CONTENT_GROUP (nhóm nội dung).
CREATE TABLE ofc_catalogs (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    category VARCHAR(24) NOT NULL,
    name VARCHAR(160) NOT NULL,
    active BOOLEAN NOT NULL,
    row_version BIGINT NOT NULL,
    CONSTRAINT uk_ofc_catalog UNIQUE (category, name)
);
-- scope_key = storage|type, so a NULL storage/type still takes part in the unique key.
CREATE TABLE ofc_approval_policies (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    storage_id VARCHAR(36),
    type_id VARCHAR(36),
    scope_key VARCHAR(80) NOT NULL,
    approver_user_id VARCHAR(255) NOT NULL,
    row_version BIGINT NOT NULL,
    CONSTRAINT uk_ofc_policy_scope UNIQUE (scope_key),
    CONSTRAINT fk_ofc_policy_storage FOREIGN KEY (storage_id) REFERENCES ofc_storages (id),
    CONSTRAINT fk_ofc_policy_type FOREIGN KEY (type_id) REFERENCES ofc_catalogs (id)
);
CREATE TABLE ofc_approval_delegations (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    delegator_user_id VARCHAR(255) NOT NULL,
    delegate_user_id VARCHAR(255) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    reason VARCHAR(500),
    created_by VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6)
);
CREATE INDEX idx_ofc_delegation_delegate ON ofc_approval_delegations (delegate_user_id, start_date, end_date);
CREATE INDEX idx_ofc_delegation_delegator ON ofc_approval_delegations (delegator_user_id, start_date, end_date);

CREATE TABLE ofc_documents (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    kind VARCHAR(16) NOT NULL,
    type_id VARCHAR(36) NOT NULL,
    storage_id VARCHAR(36) NOT NULL,
    group_id VARCHAR(36),
    title VARCHAR(500) NOT NULL,
    document_number VARCHAR(100),
    sender_unit VARCHAR(255),
    sender_department VARCHAR(255),
    sender_date DATE,
    sender_phone VARCHAR(32),
    sender_email VARCHAR(255),
    sender_address VARCHAR(500),
    source_number VARCHAR(100),
    note VARCHAR(2000),
    content TEXT,
    issue_date DATE,
    effective_date DATE,
    expiry_date DATE,
    urgent BOOLEAN NOT NULL,
    confidential BOOLEAN NOT NULL,
    notify_email BOOLEAN NOT NULL,
    status VARCHAR(24) NOT NULL,
    approver_user_id VARCHAR(255),
    created_by VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL,
    CONSTRAINT fk_ofc_document_type FOREIGN KEY (type_id) REFERENCES ofc_catalogs (id),
    CONSTRAINT fk_ofc_document_group FOREIGN KEY (group_id) REFERENCES ofc_catalogs (id),
    CONSTRAINT fk_ofc_document_storage FOREIGN KEY (storage_id) REFERENCES ofc_storages (id)
);
CREATE INDEX idx_ofc_document_list ON ofc_documents (storage_id, kind, status, created_at);
CREATE INDEX idx_ofc_document_created ON ofc_documents (created_at);
CREATE INDEX idx_ofc_document_approver ON ofc_documents (approver_user_id, status);

CREATE TABLE ofc_document_participants (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    document_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    role VARCHAR(16) NOT NULL,
    source VARCHAR(24) NOT NULL,
    added_by VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_ofc_participant UNIQUE (document_id, user_id, role),
    CONSTRAINT fk_ofc_participant_document FOREIGN KEY (document_id) REFERENCES ofc_documents (id)
);
CREATE INDEX idx_ofc_participant_user ON ofc_document_participants (user_id, role, document_id);
CREATE TABLE ofc_document_attachments (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    document_id VARCHAR(36) NOT NULL,
    file_id VARCHAR(36) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_ofc_attachment_document FOREIGN KEY (document_id) REFERENCES ofc_documents (id),
    CONSTRAINT fk_ofc_attachment_file FOREIGN KEY (file_id) REFERENCES plt_files (id)
);
CREATE TABLE ofc_comments (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    document_id VARCHAR(36) NOT NULL,
    author_user_id VARCHAR(255) NOT NULL,
    body VARCHAR(4000) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_ofc_comment_document FOREIGN KEY (document_id) REFERENCES ofc_documents (id)
);
CREATE INDEX idx_ofc_comment_document ON ofc_comments (document_id, created_at);
CREATE TABLE ofc_tasks (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    document_id VARCHAR(36) NOT NULL,
    title VARCHAR(500) NOT NULL,
    assignee_user_id VARCHAR(255) NOT NULL,
    due_date DATE,
    done BOOLEAN NOT NULL,
    done_at DATETIME(6),
    created_by VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL,
    CONSTRAINT fk_ofc_task_document FOREIGN KEY (document_id) REFERENCES ofc_documents (id)
);
CREATE INDEX idx_ofc_task_document ON ofc_tasks (document_id, created_at);
CREATE TABLE ofc_document_views (
    document_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    first_viewed_at DATETIME(6) NOT NULL,
    last_viewed_at DATETIME(6) NOT NULL,
    PRIMARY KEY (document_id, user_id),
    CONSTRAINT fk_ofc_view_document FOREIGN KEY (document_id) REFERENCES ofc_documents (id)
);
CREATE TABLE ofc_favorites (
    document_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    PRIMARY KEY (document_id, user_id),
    CONSTRAINT fk_ofc_favorite_document FOREIGN KEY (document_id) REFERENCES ofc_documents (id)
);
-- Append-only: document workflow history, downloads and configuration changes.
CREATE TABLE ofc_audit_events (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    entity_type VARCHAR(24) NOT NULL,
    entity_id VARCHAR(36) NOT NULL,
    action VARCHAR(32) NOT NULL,
    actor_user_id VARCHAR(255) NOT NULL,
    on_behalf_of VARCHAR(255),
    detail VARCHAR(2000),
    created_at DATETIME(6) NOT NULL
);
CREATE INDEX idx_ofc_audit_entity ON ofc_audit_events (entity_type, entity_id, created_at);
