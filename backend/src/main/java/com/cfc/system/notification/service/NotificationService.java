package com.cfc.system.notification.service;

import com.cfc.system.notification.dto.NotificationResponse;
import com.cfc.system.notification.entity.Notification;
import com.cfc.system.account.entity.User;
import com.cfc.system.notification.enums.NotificationPriority;
import com.cfc.system.notification.enums.NotificationType;
import com.cfc.system.notification.repository.NotificationRepository;
import com.cfc.system.account.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public NotificationResponse createNotification(
            String recipientId,
            String senderId,
            NotificationType type,
            String title,
            String message,
            String targetUrl,
            String sourceType,
            String sourceId,
            NotificationPriority priority
    ) {
        if (sourceType != null && sourceId != null
                && notificationRepository.existsByRecipientIdAndTypeAndSourceTypeAndSourceId(recipientId, type, sourceType, sourceId)) {
            return null;
        }

        User recipient = userRepository.findById(recipientId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người nhận thông báo"));
        User sender = senderId == null ? null : userRepository.findById(senderId).orElse(null);

        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setSender(sender);
        notification.setType(type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setTargetUrl(targetUrl);
        notification.setSourceType(sourceType);
        notification.setSourceId(sourceId);
        notification.setPriority(priority == null ? NotificationPriority.NORMAL : priority);

        return NotificationResponse.from(notificationRepository.save(notification));
    }

    public Page<NotificationResponse> getNotificationsForUserPaged(String recipientId, boolean unreadOnly, Pageable pageable) {
        return getNotificationsForUserPaged(recipientId, unreadOnly, null, pageable);
    }

    public Page<NotificationResponse> getNotificationsForUserPaged(String recipientId, boolean unreadOnly,
                                                                     List<NotificationType> types, Pageable pageable) {
        Page<Notification> page = notificationRepository.search(recipientId, types, unreadOnly, pageable);
        return page.map(NotificationResponse::from);
    }

    public List<NotificationResponse> getNotificationsForUser(String recipientId) {
        return notificationRepository.findByRecipientIdOrderByCreatedAtDesc(recipientId)
                .stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Transactional
    public NotificationResponse markAsRead(String notificationId, String recipientId) {
        Notification notification = notificationRepository.findByIdAndRecipientId(notificationId, recipientId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy thông báo"));
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(LocalDateTime.now());
        }
        return NotificationResponse.from(notificationRepository.save(notification));
    }

    @Transactional
    public int markAllAsRead(String recipientId) {
        return notificationRepository.markAllAsRead(recipientId, LocalDateTime.now());
    }

    public long getUnreadCount(String recipientId) {
        return notificationRepository.countByRecipientIdAndIsReadFalse(recipientId);
    }

    public List<NotificationResponse> getUnreadSince(String recipientId, LocalDateTime since) {
        return notificationRepository.findUnreadSince(recipientId, since)
                .stream()
                .map(NotificationResponse::from)
                .toList();
    }

    public void pushRealtime(String recipientId, NotificationResponse payload) {
        messagingTemplate.convertAndSendToUser(recipientId, "/queue/notifications", payload);
    }
}
