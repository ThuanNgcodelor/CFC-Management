ALTER TABLE hr_health_portal_rows DROP CONSTRAINT ck_hr_health_portal_email_status;

ALTER TABLE hr_health_portal_rows
    ADD CONSTRAINT ck_hr_health_portal_email_status
        CHECK (email_status IN ('PENDING', 'SENT', 'FAILED', 'SKIPPED'));
