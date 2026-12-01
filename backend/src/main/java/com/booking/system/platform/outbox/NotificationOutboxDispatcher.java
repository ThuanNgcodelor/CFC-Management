package com.booking.system.platform.outbox;

import com.booking.system.notification.dto.NotificationResponse;
import com.booking.system.notification.event.NotificationDelivery;
import com.booking.system.notification.event.NotificationEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationOutboxDispatcher {

    private static final int BATCH_SIZE = 20;
    private static final int DONE_RETENTION_DAYS = 30;

    private final NotificationOutbox outbox;
    private final NotificationDelivery delivery;

    @Scheduled(fixedDelayString = "${cfc.outbox.poll-interval-ms:3000}")
    public void dispatch() {
        for (NotificationOutbox.Claimed row : outbox.claim(BATCH_SIZE)) {
            deliver(row);
        }
    }

    @Scheduled(cron = "0 45 2 * * *")
    public void purge() {
        outbox.purgeDone(LocalDateTime.now().minusDays(DONE_RETENTION_DAYS));
    }

    private void deliver(NotificationOutbox.Claimed row) {
        NotificationEvent event = row.event();
        NotificationResponse payload;
        try {
            payload = delivery.persist(event);
            outbox.markDone(row.id());
        } catch (Exception exception) {
            log.error("Outbox {} attempt {} failed for source {}:{}", row.id(), row.attempts(),
                    event.sourceType(), event.sourceId(), exception);
            outbox.markFailed(row.id(), row.attempts());
            return;
        }
        // The database notification is the source of truth; the channels below are best effort
        // and only run for a newly created notification so a retry never repeats them.
        if (payload != null) {
            bestEffort("realtime", event, () -> delivery.pushRealtime(event, payload));
            bestEffort("email", event, () -> delivery.sendEmail(event));
            bestEffort("push", event, () -> delivery.sendPush(event, payload));
        }
    }

    private static void bestEffort(String channel, NotificationEvent event, Runnable action) {
        try {
            action.run();
        } catch (Exception exception) {
            log.warn("Outbox {} delivery failed for recipient {} source {}:{}", channel, event.recipientId(),
                    event.sourceType(), event.sourceId(), exception);
        }
    }
}
