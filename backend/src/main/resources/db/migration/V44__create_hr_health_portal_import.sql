CREATE TABLE hr_health_portal_batches (
    id VARCHAR(36) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_sha256 CHAR(64) NOT NULL,
    uploaded_by VARCHAR(320) NOT NULL,
    uploaded_at DATETIME(6) NOT NULL,
    total_rows INT NOT NULL DEFAULT 0,
    matched_count INT NOT NULL DEFAULT 0,
    sent_count INT NOT NULL DEFAULT 0,
    failed_count INT NOT NULL DEFAULT 0,
    status VARCHAR(16) NOT NULL DEFAULT 'PREVIEWED',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by_actor VARCHAR(320) NOT NULL,
    updated_by_actor VARCHAR(320) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_hr_health_portal_batches PRIMARY KEY (id),
    CONSTRAINT uk_hr_health_portal_batch_sha UNIQUE (file_sha256),
    CONSTRAINT ck_hr_health_portal_batch_status CHECK (status IN ('PREVIEWED', 'CONFIRMED')),
    INDEX idx_hr_health_portal_batch_uploaded (uploaded_at)
);

CREATE TABLE hr_health_portal_rows (
    id VARCHAR(36) NOT NULL,
    batch_id VARCHAR(36) NOT NULL,
    source_row_number INT NOT NULL,
    employee_code VARCHAR(32) NULL,
    full_name_in_file VARCHAR(255) NULL,
    department_in_file VARCHAR(255) NULL,
    username VARCHAR(255) NULL,
    web_url VARCHAR(500) NULL,
    match_status VARCHAR(32) NOT NULL,
    employee_id VARCHAR(36) NULL,
    resolved_email VARCHAR(320) NULL,
    email_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    email_error VARCHAR(1000) NULL,
    sent_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    created_by_actor VARCHAR(320) NOT NULL,
    updated_by_actor VARCHAR(320) NOT NULL,
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_hr_health_portal_rows PRIMARY KEY (id),
    CONSTRAINT uk_hr_health_portal_row_number UNIQUE (batch_id, source_row_number),
    CONSTRAINT fk_hr_health_portal_row_batch FOREIGN KEY (batch_id)
        REFERENCES hr_health_portal_batches(id) ON DELETE CASCADE,
    CONSTRAINT fk_hr_health_portal_row_employee FOREIGN KEY (employee_id)
        REFERENCES hr_employees(id) ON DELETE SET NULL,
    CONSTRAINT ck_hr_health_portal_match_status CHECK (
        match_status IN ('MATCHED', 'EMPLOYEE_NOT_FOUND', 'NO_EMAIL', 'DUPLICATE_IN_FILE')
    ),
    CONSTRAINT ck_hr_health_portal_email_status CHECK (email_status IN ('PENDING', 'SENT', 'FAILED')),
    INDEX idx_hr_health_portal_row_employee_code (employee_code)
);
