-- Admin-changeable root for the content-addressed file store (plt_files). A single active row;
-- the previous CFC_FILES_ROOT/cfc.files.root env value seeds it on first read when the table is empty.
CREATE TABLE plt_file_storage_config (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    root_path VARCHAR(1000) NOT NULL,
    updated_by VARCHAR(255) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    row_version BIGINT NOT NULL
);

-- One row per root-change attempt. Resumable: a file already present and verified at to_root is
-- skipped on retry. from_root is never deleted until status = DONE.
CREATE TABLE plt_file_storage_migration_jobs (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    from_root VARCHAR(1000) NOT NULL,
    to_root VARCHAR(1000) NOT NULL,
    status VARCHAR(16) NOT NULL,
    total_files INT NOT NULL,
    copied_files INT NOT NULL,
    failed_files INT NOT NULL,
    error_message VARCHAR(2000),
    started_by VARCHAR(255) NOT NULL,
    started_at DATETIME(6) NOT NULL,
    finished_at DATETIME(6)
);
CREATE INDEX idx_plt_storage_job_status ON plt_file_storage_migration_jobs (status, started_at);
