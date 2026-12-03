-- Idempotency tracking for the daily "đến hạn / quá hạn hiệu lực" reminder job
-- (OfficeExpiryReminderService): each column is set once per document so a re-run
-- of the scheduled job never re-notifies the same stage.
ALTER TABLE ofc_documents ADD COLUMN expiry_warned_at DATETIME(6) NULL;
ALTER TABLE ofc_documents ADD COLUMN expiry_overdue_notified_at DATETIME(6) NULL;
