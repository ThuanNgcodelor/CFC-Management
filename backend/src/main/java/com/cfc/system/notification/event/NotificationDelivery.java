package com.cfc.system.notification.event;

import com.cfc.system.notification.dto.NotificationResponse;
import com.cfc.system.notification.entity.PushSubscription;
import com.cfc.system.account.entity.User;
import com.cfc.system.notification.enums.NotificationType;
import com.cfc.system.account.repository.UserRepository;
import com.cfc.system.notification.service.EmailService;
import com.cfc.system.notification.service.NotificationService;
import com.cfc.system.notification.service.PushService;
import com.cfc.system.notification.service.PushSubscriptionService;
import com.cfc.system.platform.officeview.OfficeViewLinkTokens;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** Delivery steps shared by the after-commit listener and the outbox dispatcher. */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationDelivery {

    private final NotificationService notificationService;
    private final EmailService emailService;
    private final UserRepository userRepository;
    private final PushService pushService;
    private final PushSubscriptionService pushSubscriptionService;
    private final OfficeViewLinkTokens officeViewLinkTokens;

    /** Returns null when the same notification already exists. */
    public NotificationResponse persist(NotificationEvent event) {
        return notificationService.createNotification(
                event.recipientId(), event.senderId(), event.type(), event.title(), event.message(),
                event.targetUrl(), event.sourceType(), event.sourceId(), event.priority());
    }

    public void pushRealtime(NotificationEvent event, NotificationResponse payload) {
        notificationService.pushRealtime(event.recipientId(), payload);
    }

    public void sendEmail(NotificationEvent event) {
        if (event.emailInstruction() == null) {
            return;
        }

        User recipient = userRepository.findById(event.recipientId()).orElse(null);
        if (recipient == null) {
            return;
        }

        NotificationEvent.EmailInstruction email = event.emailInstruction();
        if (email.type() == NotificationEvent.EmailType.OFFICE_DOCUMENT) {
            emailService.sendOfficeEmail(recipient.getEmail(), event.title(), event.message(),
                    officeViewPath(email, event));
        } else if (email.type() == NotificationEvent.EmailType.BOOKING_CREATED_TO_ADMIN) {
            emailService.sendBookingCreatedEmailToAdmin(
                    recipient.getEmail(),
                    email.requesterName(),
                    email.resourceType(),
                    email.title(),
                    email.bookingDetails()
            );
        } else if (email.type() == NotificationEvent.EmailType.BOOKING_APPROVED) {
            emailService.sendBookingApprovedEmail(
                    recipient.getEmail(), email.resourceType(), email.title(), email.bookingDetails());
        } else if (email.type() == NotificationEvent.EmailType.BOOKING_REJECTED) {
            emailService.sendBookingRejectedEmail(
                    recipient.getEmail(), email.resourceType(), email.title(), email.reason(), email.bookingDetails());
        } else if (email.type() == NotificationEvent.EmailType.PROFILE_UPDATE_REQUESTED_TO_ADMIN) {
            emailService.sendProfileUpdateRequestedEmailToAdmin(
                    recipient.getEmail(),
                    email.requesterName(),
                    email.title()
            );
        } else if (email.type() == NotificationEvent.EmailType.PROFILE_UPDATE_APPROVED) {
            emailService.sendProfileUpdateApprovedEmail(
                    recipient.getEmail(),
                    email.title()
            );
        } else if (email.type() == NotificationEvent.EmailType.PROFILE_UPDATE_REJECTED) {
            emailService.sendProfileUpdateRejectedEmail(
                    recipient.getEmail(),
                    email.title(),
                    email.reason()
            );
        } else if (email.type() == NotificationEvent.EmailType.ACCOUNT_REGISTRATION_PENDING) {
            emailService.sendAccountRegistrationPendingEmail(recipient.getEmail(), email.requesterName());
        } else if (email.type() == NotificationEvent.EmailType.ACCOUNT_REGISTRATION_APPROVED) {
            emailService.sendAccountRegistrationApprovedEmail(recipient.getEmail(), email.requesterName());
        } else if (email.type() == NotificationEvent.EmailType.ACCOUNT_REGISTRATION_REJECTED) {
            emailService.sendAccountRegistrationRejectedEmail(
                    recipient.getEmail(), email.requesterName(), email.reason());
        }
    }

    /** Mints a no-login "Mở văn bản" link for non-confidential documents; never breaks email sending on failure. */
    private String officeViewPath(NotificationEvent.EmailInstruction email, NotificationEvent event) {
        if (email.officeDocumentId() == null || email.officeConfidential()) {
            return event.targetUrl();
        }
        try {
            return "/o/view/" + officeViewLinkTokens.sign(email.officeDocumentId(), event.recipientId());
        } catch (Exception e) {
            log.warn("Could not mint Office view link, falling back to authenticated URL: {}", e.getMessage());
            return event.targetUrl();
        }
    }

    public void sendPush(NotificationEvent event, NotificationResponse notification) {
        if (notification == null) {
            return;
        }

        Map<String, Object> pushPayload = new LinkedHashMap<>();
        long unreadCount = notificationService.getUnreadCount(event.recipientId());
        pushPayload.put("id", notification.getId());
        pushPayload.put("type", notification.getType());
        pushPayload.put("title", notification.getTitle());
        pushPayload.put("message", notification.getMessage());
        pushPayload.put("description", notification.getDescription());
        pushPayload.put("targetUrl", resolvePushTargetUrl(event, notification));
        pushPayload.put("sourceType", notification.getSourceType());
        pushPayload.put("sourceId", notification.getSourceId());
        pushPayload.put("priority", notification.getPriority());
        pushPayload.put("createdAt", notification.getCreatedAt() == null ? null : notification.getCreatedAt().toString());
        pushPayload.put("unreadCount", unreadCount);
        pushPayload.put("badgeCount", unreadCount);

        for (PushSubscription subscription : pushSubscriptionService.findActiveByUser(event.recipientId())) {
            pushService.sendPush(subscription, pushPayload);
        }
    }

    private String resolvePushTargetUrl(NotificationEvent event, NotificationResponse notification) {
        if (event.type() == NotificationType.BOOKING_PENDING_APPROVAL
                && event.sourceId() != null
                && ("BOOKING_ROOM".equals(event.sourceType()) || "BOOKING_CAR".equals(event.sourceType()))) {
            return "/admin/approvals/" + event.sourceId();
        }
        if (event.type() == NotificationType.PROFILE_UPDATE_REQUESTED && event.sourceId() != null) {
            return "/admin/profile-approvals/" + event.sourceId();
        }
        if (event.type() == NotificationType.PROFILE_UPDATE_APPROVED
                || event.type() == NotificationType.PROFILE_UPDATE_REJECTED) {
            return "/profile";
        }
        if (event.type() == NotificationType.ACCOUNT_REGISTRATION_REQUESTED) {
            return "/admin/users?tab=pending";
        }
        if (event.type() == NotificationType.ACCOUNT_REGISTRATION_APPROVED
                || event.type() == NotificationType.ACCOUNT_REGISTRATION_REJECTED
                || event.type() == NotificationType.ACCOUNT_REGISTRATION_PENDING) {
            return "/login";
        }
        return notification.getTargetUrl();
    }
}
