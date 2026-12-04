-- Cho OfficeNotifier truyền document id + cờ bảo mật qua outbox, để NotificationDelivery có thể mint
-- link xem-không-đăng-nhập cho email mà KHÔNG đổi target_url dùng cho thông báo trong app / Web Push.
ALTER TABLE plt_notification_outbox ADD COLUMN office_document_id VARCHAR(36) NULL;
ALTER TABLE plt_notification_outbox ADD COLUMN office_confidential BOOLEAN NOT NULL DEFAULT FALSE;
