package com.cfc.system.office.service;

import com.cfc.system.notification.enums.NotificationType;
import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.entity.OfficeParticipant;
import com.cfc.system.office.entity.OfficeTypes.Status;
import com.cfc.system.office.repository.OfficeDocumentRepository;
import com.cfc.system.office.repository.OfficeParticipantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Proactive "sắp đến hạn / đã quá hạn hiệu lực" reminders for ISSUED documents — see
 * {@link OfficeExpiryReminderJob}. Only fires once per document per stage
 * ({@code expiryWarnedAt} / {@code expiryOverdueNotifiedAt}); the per-recipient outbox dedup
 * ({@code NotificationService#createNotification}, keyed on document id as the event/source id)
 * is a second, independent safety net.
 */
@Service
@RequiredArgsConstructor
public class OfficeExpiryReminderService {

    private final OfficeDocumentRepository documents;
    private final OfficeParticipantRepository participants;
    private final OfficeNotifier notifier;

    @Transactional
    public int sendDueReminders(LocalDate today, int warnDaysBefore) {
        LocalDate warnThreshold = today.plusDays(Math.max(0, warnDaysBefore));
        List<OfficeDocument> changed = new ArrayList<>();
        int sent = 0;

        for (OfficeDocument document : documents
                .findByStatusAndArchivedFalseAndDeletedAtIsNullAndExpiryDateIsNotNullAndExpiryWarnedAtIsNull(Status.ISSUED)) {
            LocalDate expiry = document.getExpiryDate();
            if (!expiry.isBefore(today) && !expiry.isAfter(warnThreshold)) {
                notifyAudience(document, NotificationType.OFFICE_EXPIRING_SOON, "Văn bản sắp đến hạn hiệu lực");
                document.setExpiryWarnedAt(LocalDateTime.now());
                changed.add(document);
                sent++;
            }
        }

        for (OfficeDocument document : documents
                .findByStatusAndArchivedFalseAndDeletedAtIsNullAndExpiryDateIsNotNullAndExpiryOverdueNotifiedAtIsNull(Status.ISSUED)) {
            if (document.getExpiryDate().isBefore(today)) {
                notifyAudience(document, NotificationType.OFFICE_EXPIRED, "Văn bản đã quá hạn hiệu lực");
                document.setExpiryOverdueNotifiedAt(LocalDateTime.now());
                changed.add(document);
                sent++;
            }
        }

        if (!changed.isEmpty()) {
            documents.saveAll(changed);
        }
        return sent;
    }

    private void notifyAudience(OfficeDocument document, NotificationType type, String heading) {
        Set<String> recipients = new LinkedHashSet<>();
        for (OfficeParticipant participant : participants.findByDocumentIdOrderByCreatedAtAsc(document.getId())) {
            recipients.add(participant.getUserId());
        }
        if (recipients.isEmpty()) {
            return;
        }
        // No human sender for a system job; document id doubles as the dedup/event id.
        notifier.document(recipients, null, type, heading, document, null, document.getId(), document.isNotifyEmail());
    }
}
