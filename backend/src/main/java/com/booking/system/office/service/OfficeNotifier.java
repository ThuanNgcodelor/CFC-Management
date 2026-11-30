package com.booking.system.office.service;

import com.booking.system.notification.enums.NotificationType;
import com.booking.system.office.entity.OfficeDocument;
import com.booking.system.platform.outbox.NotificationOutbox;
import com.booking.system.platform.outbox.NotificationOutbox.Message;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class OfficeNotifier {

    private static final String SOURCE_TYPE = "OFFICE_EVENT";

    private final NotificationOutbox outbox;

    /** Never notifies the sender about their own action. */
    public void document(Collection<String> recipients, String senderId, NotificationType type, String heading,
                         OfficeDocument document, String extra, String eventId, boolean email) {
        // Tiêu đề văn bản bảo mật không đưa ra email hay màn hình khóa.
        String name = document.isConfidential() ? "Văn bản bảo mật" : document.getTitle();
        String message = extra == null || extra.isBlank() || document.isConfidential() ? name : name + " — " + extra;
        send(recipients, senderId, type, heading, message, "/office/documents/" + document.getId(), eventId, email);
    }

    public void send(Collection<String> recipients, String senderId, NotificationType type, String heading,
                     String message, String targetUrl, String eventId, boolean email) {
        Set<String> unique = new LinkedHashSet<>(recipients);
        unique.remove(senderId);
        unique.remove(null);
        List<Message> messages = unique.stream().map(recipient -> new Message(recipient, senderId, type, heading,
                message, targetUrl, SOURCE_TYPE, eventId, email)).toList();
        if (!messages.isEmpty()) {
            outbox.enqueue(messages);
        }
    }
}
