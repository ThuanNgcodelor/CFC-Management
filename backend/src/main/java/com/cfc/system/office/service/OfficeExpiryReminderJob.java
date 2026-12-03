package com.cfc.system.office.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;

@Component
@RequiredArgsConstructor
class OfficeExpiryReminderJob {

    private static final Logger log = LoggerFactory.getLogger(OfficeExpiryReminderJob.class);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final OfficeExpiryReminderService service;

    @Value("${app.office.expiry-reminder.warn-days-before:3}")
    private int warnDaysBefore;

    @Scheduled(cron = "${app.office.expiry-reminder.cron:0 0 7 * * *}", zone = "Asia/Ho_Chi_Minh")
    void sendDueReminders() {
        try {
            int sent = service.sendDueReminders(LocalDate.now(BUSINESS_ZONE), warnDaysBefore);
            if (sent > 0) {
                log.info("Office expiry reminder sent {} document notice(s)", sent);
            }
        } catch (RuntimeException exception) {
            log.error("Office expiry reminder job failed: {}", exception.getClass().getSimpleName());
        }
    }
}
