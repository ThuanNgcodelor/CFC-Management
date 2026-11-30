package com.booking.system.notification.event;

import com.booking.system.notification.dto.NotificationResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;


@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventListener {

    private final NotificationDelivery delivery;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(NotificationEvent event) {
        NotificationResponse payload = null;
        try {
            payload = delivery.persist(event);
            if (payload != null) {
                delivery.pushRealtime(event, payload);
            }
        } catch (Exception ex) {
            log.error("Failed to persist or push notification for recipient {} source {}:{}",
                    event.recipientId(), event.sourceType(), event.sourceId(), ex);
        }

        try {
            delivery.sendEmail(event);
        } catch (Exception ex) {
            log.error("Failed to trigger notification email for recipient {}", event.recipientId(), ex);
        }

        try {
            delivery.sendPush(event, payload);
        } catch (Exception ex) {
            log.error("Failed to trigger Web Push for recipient {}", event.recipientId(), ex);
        }
    }
}
