-- Nested folder tree for CONTENT_GROUP catalogs (mirrors ofc_storages.parent_id) with an optional
-- visibility restriction, a managed "Gửi bởi" sender catalog, and document lifecycle flags
-- (archived / soft-deleted) layered on top of the existing ofc_documents.status workflow.
ALTER TABLE ofc_catalogs ADD COLUMN parent_id VARCHAR(36);
ALTER TABLE ofc_catalogs ADD COLUMN restricted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE ofc_catalogs ADD CONSTRAINT fk_ofc_catalog_parent FOREIGN KEY (parent_id) REFERENCES ofc_catalogs (id);

CREATE TABLE ofc_catalog_members (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    catalog_id VARCHAR(36) NOT NULL,
    user_id VARCHAR(255) NOT NULL,
    CONSTRAINT uk_ofc_catalog_member UNIQUE (catalog_id, user_id),
    CONSTRAINT fk_ofc_catalog_member_catalog FOREIGN KEY (catalog_id) REFERENCES ofc_catalogs (id)
);
CREATE INDEX idx_ofc_catalog_member_user ON ofc_catalog_members (user_id);

ALTER TABLE ofc_documents ADD COLUMN sender_group_id VARCHAR(36);
ALTER TABLE ofc_documents ADD CONSTRAINT fk_ofc_document_sender_group FOREIGN KEY (sender_group_id) REFERENCES ofc_catalogs (id);
ALTER TABLE ofc_documents ADD COLUMN archived BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE ofc_documents ADD COLUMN archived_at DATETIME(6);
ALTER TABLE ofc_documents ADD COLUMN archived_by VARCHAR(255);
ALTER TABLE ofc_documents ADD COLUMN deleted_at DATETIME(6);
ALTER TABLE ofc_documents ADD COLUMN deleted_by VARCHAR(255);
CREATE INDEX idx_ofc_document_archived ON ofc_documents (archived, deleted_at);
