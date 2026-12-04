package com.cfc.system.platform.outbox;

import com.cfc.system.notification.enums.NotificationPriority;
import com.cfc.system.notification.enums.NotificationType;
import com.cfc.system.notification.event.NotificationEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Durable notifications: rows commit together with the business change, so a crash between commit
 * and delivery cannot lose a request waiting for approval.
 */
@Repository
@RequiredArgsConstructor
public class NotificationOutbox {

    static final int MAX_ATTEMPTS = 8;
    private static final int LEASE_MINUTES = 2;
    private static final int TITLE_LIMIT = 255;
    private static final int MESSAGE_LIMIT = 500;

    private final JdbcTemplate jdbc;

    public record Message(String recipientId, String senderId, NotificationType type, String title, String message,
                          String targetUrl, String sourceType, String sourceId, boolean sendEmail,
                          String officeDocumentId, boolean officeConfidential) {
        public Message(String recipientId, String senderId, NotificationType type, String title, String message,
                      String targetUrl, String sourceType, String sourceId, boolean sendEmail) {
            this(recipientId, senderId, type, title, message, targetUrl, sourceType, sourceId, sendEmail, null, false);
        }
    }

    record Claimed(String id, int attempts, NotificationEvent event) {
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(List<Message> messages) {
        LocalDateTime now = LocalDateTime.now();
        jdbc.batchUpdate("""
                INSERT INTO plt_notification_outbox (id, recipient_id, sender_id, notification_type, title, message,
                    target_url, source_type, source_id, send_email, office_document_id, office_confidential,
                    status, attempts, next_attempt_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', 0, ?, ?)
                """, messages.stream().map(message -> new Object[]{
                UUID.randomUUID().toString(), message.recipientId(), message.senderId(), message.type().name(),
                limit(message.title(), TITLE_LIMIT), limit(message.message(), MESSAGE_LIMIT), message.targetUrl(),
                message.sourceType(), message.sourceId(), message.sendEmail(), message.officeDocumentId(),
                message.officeConfidential(), now, now}).toList());
    }

    /** Claims due rows; the lease makes a row retryable if this process dies while delivering. */
    @Transactional
    public List<Claimed> claim(int limit) {
        LocalDateTime now = LocalDateTime.now();
        List<Claimed> claimed = jdbc.query("""
                SELECT * FROM plt_notification_outbox WHERE status = 'PENDING' AND next_attempt_at <= ?
                ORDER BY next_attempt_at LIMIT ? FOR UPDATE SKIP LOCKED
                """, (row, index) -> new Claimed(row.getString("id"), row.getInt("attempts") + 1,
                new NotificationEvent(row.getString("recipient_id"), row.getString("sender_id"),
                        NotificationType.valueOf(row.getString("notification_type")), row.getString("title"),
                        row.getString("message"), row.getString("target_url"), row.getString("source_type"),
                        row.getString("source_id"), NotificationPriority.NORMAL,
                        row.getBoolean("send_email") ? new NotificationEvent.EmailInstruction(
                                NotificationEvent.EmailType.OFFICE_DOCUMENT, null, null, null, null,
                                row.getString("office_document_id"), row.getBoolean("office_confidential")) : null)),
                now, limit);
        jdbc.batchUpdate("UPDATE plt_notification_outbox SET attempts = ?, next_attempt_at = ? WHERE id = ?",
                claimed.stream().map(row -> new Object[]{
                        row.attempts(), now.plusMinutes(LEASE_MINUTES), row.id()}).toList());
        return claimed;
    }

    @Transactional
    public void markDone(String id) {
        jdbc.update("UPDATE plt_notification_outbox SET status = 'DONE' WHERE id = ?", id);
    }

    /** Retries with exponential backoff; gives up as DEAD so a broken row cannot loop forever. */
    @Transactional
    public void markFailed(String id, int attempts) {
        jdbc.update("UPDATE plt_notification_outbox SET status = ?, next_attempt_at = ? WHERE id = ?",
                attempts >= MAX_ATTEMPTS ? "DEAD" : "PENDING",
                LocalDateTime.now().plusSeconds(15L << Math.min(attempts, MAX_ATTEMPTS)), id);
    }

    @Transactional
    public int purgeDone(LocalDateTime before) {
        return jdbc.update("DELETE FROM plt_notification_outbox WHERE status = 'DONE' AND created_at < ?", before);
    }

    private static String limit(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max - 1) + "…";
    }
}
