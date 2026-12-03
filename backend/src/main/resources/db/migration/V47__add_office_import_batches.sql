-- Bulk import of already-scanned PDFs/images (one row per legacy document). Kept for audit; an
-- issued document created from a batch is immutable like any other (see ofc_documents).
CREATE TABLE ofc_import_batches (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    source_file_name VARCHAR(255) NOT NULL,
    total_rows INT NOT NULL,
    imported_rows INT NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL
);
CREATE TABLE ofc_import_batch_rows (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    batch_id VARCHAR(36) NOT NULL,
    document_id VARCHAR(36) NOT NULL,
    row_index INT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    CONSTRAINT fk_ofc_import_row_batch FOREIGN KEY (batch_id) REFERENCES ofc_import_batches (id),
    CONSTRAINT fk_ofc_import_row_document FOREIGN KEY (document_id) REFERENCES ofc_documents (id)
);
CREATE INDEX idx_ofc_import_row_batch ON ofc_import_batch_rows (batch_id, row_index);
