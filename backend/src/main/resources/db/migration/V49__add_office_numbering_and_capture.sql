-- Document numbering template engine (opt-in per DOCUMENT_TYPE catalog, OFF by default for every
-- existing and new type: numbering_template starts NULL and only an admin enabling it on a specific
-- type changes behavior for that type's documents), the "sổ văn bản" book that owns the counter, an
-- optional issuing-unit code per storage for the {publisher} variable, and the phone-capture session
-- tables for "quét trực tiếp" (software-only; no physical scanner integration).
ALTER TABLE ofc_catalogs ADD COLUMN numbering_template VARCHAR(255);
ALTER TABLE ofc_catalogs ADD COLUMN manual_override_allowed BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE ofc_storages ADD COLUMN issuing_unit_code VARCHAR(50);

CREATE TABLE ofc_document_books (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    storage_id VARCHAR(36) NOT NULL,
    type_id VARCHAR(36),
    name VARCHAR(160) NOT NULL,
    counter BIGINT NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    row_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_ofc_book_storage FOREIGN KEY (storage_id) REFERENCES ofc_storages (id),
    CONSTRAINT fk_ofc_book_type FOREIGN KEY (type_id) REFERENCES ofc_catalogs (id)
);
CREATE INDEX idx_ofc_book_storage ON ofc_document_books (storage_id);

ALTER TABLE ofc_documents ADD COLUMN book_id VARCHAR(36);
ALTER TABLE ofc_documents ADD CONSTRAINT fk_ofc_document_book FOREIGN KEY (book_id) REFERENCES ofc_document_books (id);

-- Temporary, owner-scoped capture sessions bound to one draft/editable document; mirrors the existing
-- hr_ocr_capture_* tables (JDBC-managed, image bytes held as a transient BLOB until confirm promotes
-- them into plt_files/ofc_document_attachments). Never creates a document on its own.
CREATE TABLE ofc_capture_sessions (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    document_id VARCHAR(36) NOT NULL,
    owner_user_id VARCHAR(255) NOT NULL,
    status VARCHAR(16) NOT NULL,
    revision BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_ofc_capture_session_document FOREIGN KEY (document_id) REFERENCES ofc_documents (id)
);
CREATE INDEX idx_ofc_capture_session_owner ON ofc_capture_sessions (owner_user_id, status);
CREATE INDEX idx_ofc_capture_session_expiry ON ofc_capture_sessions (expires_at);

CREATE TABLE ofc_capture_images (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    session_id VARCHAR(36) NOT NULL,
    client_id VARCHAR(36) NOT NULL,
    content_type VARCHAR(32) NOT NULL,
    sha256 VARCHAR(64) NOT NULL,
    content MEDIUMBLOB NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_ofc_capture_image_session FOREIGN KEY (session_id) REFERENCES ofc_capture_sessions (id) ON DELETE CASCADE,
    CONSTRAINT uq_ofc_capture_image_upload UNIQUE (session_id, client_id)
);
