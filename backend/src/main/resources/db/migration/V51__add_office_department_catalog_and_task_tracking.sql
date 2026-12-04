-- "Phòng ban phụ trách": category mới của OfficeCatalog (DEPARTMENT_IN_CHARGE), chỉ dùng trong Office,
-- KHÔNG phải phòng ban HR/platform. Mỗi phòng có đúng một trưởng phòng (enforced ở OfficeConfigService).
ALTER TABLE ofc_catalogs ADD COLUMN head_user_id VARCHAR(255) NULL;

-- Theo dõi tiến độ trên "Công việc" (OfficeTask) có sẵn. "Tình trạng" không có cột riêng — suy ra
-- từ progress_percent ở tầng ứng dụng (0 = chưa bắt đầu, 1-99 = đang thực hiện, 100 = hoàn thành).
ALTER TABLE ofc_tasks ADD COLUMN priority VARCHAR(16) NOT NULL DEFAULT 'MEDIUM';
ALTER TABLE ofc_tasks ADD COLUMN department_id VARCHAR(36) NULL;
ALTER TABLE ofc_tasks ADD CONSTRAINT fk_ofc_task_department FOREIGN KEY (department_id) REFERENCES ofc_catalogs (id);
ALTER TABLE ofc_tasks ADD COLUMN start_date DATE NULL;
ALTER TABLE ofc_tasks ADD COLUMN progress_percent INT NOT NULL DEFAULT 0;
ALTER TABLE ofc_tasks ADD COLUMN note VARCHAR(2000) NULL;
CREATE INDEX idx_ofc_task_department ON ofc_tasks (department_id);
