package com.cfc.system.office;

import com.cfc.system.account.entity.User;
import com.cfc.system.account.repository.UserRepository;
import com.cfc.system.notification.enums.NotificationType;
import com.cfc.system.notification.event.NotificationDelivery;
import com.cfc.system.notification.event.NotificationEvent;
import com.cfc.system.notification.event.NotificationEvent.EmailInstruction;
import com.cfc.system.notification.event.NotificationEvent.EmailType;
import com.cfc.system.notification.service.EmailService;
import com.cfc.system.notification.service.NotificationService;
import com.cfc.system.notification.service.PushService;
import com.cfc.system.notification.service.PushSubscriptionService;
import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.api.OfficeViewDtos.OfficePublicDocumentView;
import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.repository.OfficeAttachmentRepository;
import com.cfc.system.office.repository.OfficeCatalogRepository;
import com.cfc.system.office.repository.OfficeDocumentRepository;
import com.cfc.system.office.service.OfficeAttachmentService;
import com.cfc.system.office.service.OfficeViewLinkService;
import com.cfc.system.platform.files.PlatformFileRepository;
import com.cfc.system.platform.officeview.OfficeViewLinkSettings;
import com.cfc.system.platform.officeview.OfficeViewLinkTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/** Pure-unit coverage of the no-login "Mở văn bản" link: no Spring context needed. */
@ExtendWith(MockitoExtension.class)
class OfficeViewLinkServiceTest {

    @Mock OfficeDocumentRepository documents;
    @Mock OfficeAttachmentRepository attachments;
    @Mock OfficeCatalogRepository catalogs;
    @Mock PlatformFileRepository files;
    @Mock OfficeAttachmentService attachmentService;
    @Mock UserRepository userRepository;
    @Mock EmailService emailService;
    @Mock NotificationService notificationService;
    @Mock PushService pushService;
    @Mock PushSubscriptionService pushSubscriptionService;

    OfficeViewLinkTokens tokens;
    OfficeViewLinkService service;
    NotificationDelivery delivery;

    @BeforeEach
    void setUp() {
        tokens = new OfficeViewLinkTokens(new OfficeViewLinkSettings("a".repeat(32), 30));
        service = new OfficeViewLinkService(tokens, documents, attachments, catalogs, files, attachmentService);
        delivery = new NotificationDelivery(notificationService, emailService, userRepository, pushService,
                pushSubscriptionService, tokens);
    }

    private static OfficeDocument document(boolean confidential, boolean deleted) {
        OfficeDocument document = new OfficeDocument();
        document.setId("doc-1");
        document.setTitle("Công văn thử");
        document.setDocumentNumber("01/CV");
        document.setSenderUnit("Sở A");
        document.setContent("Nội dung");
        document.setConfidential(confidential);
        document.setDeletedAt(deleted ? LocalDateTime.now() : null);
        return document;
    }

    @Test
    void validTokenReturnsTheDocumentsPublicData() {
        when(documents.findById("doc-1")).thenReturn(Optional.of(document(false, false)));
        when(attachments.findByDocumentIdOrderByCreatedAtAsc("doc-1")).thenReturn(List.of());

        String token = tokens.sign("doc-1", "user-1");
        OfficePublicDocumentView view = service.view(token);

        assertThat(view.title()).isEqualTo("Công văn thử");
        assertThat(view.documentNumber()).isEqualTo("01/CV");
        assertThat(view.senderUnit()).isEqualTo("Sở A");
        assertThat(view.attachments()).isEmpty();
    }

    @Test
    void expiredOrTamperedTokenIsRejectedAsNotFoundNeverAsUnauthorized() {
        assertThatThrownBy(() -> service.view("not-a-real-token"))
                .isInstanceOfSatisfying(OfficeException.class,
                        error -> assertThat(error.status()).isEqualTo(HttpStatus.NOT_FOUND));

        String valid = tokens.sign("doc-1", "user-1");
        String tampered = valid.substring(0, valid.length() - 1) + (valid.endsWith("a") ? "b" : "a");
        assertThatThrownBy(() -> service.view(tampered))
                .isInstanceOfSatisfying(OfficeException.class,
                        error -> assertThat(error.status()).isEqualTo(HttpStatus.NOT_FOUND));

        String expired = new OfficeViewLinkTokens(new OfficeViewLinkSettings("a".repeat(32), -1))
                .sign("doc-1", "user-1");
        assertThatThrownBy(() -> service.view(expired))
                .isInstanceOfSatisfying(OfficeException.class,
                        error -> assertThat(error.status()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void documentThatBecameConfidentialOrWasDeletedAfterSigningIsRejectedAtViewTime() {
        String token = tokens.sign("doc-1", "user-1");

        when(documents.findById("doc-1")).thenReturn(Optional.of(document(true, false)));
        assertThatThrownBy(() -> service.view(token)).isInstanceOf(OfficeException.class);

        when(documents.findById("doc-1")).thenReturn(Optional.of(document(false, true)));
        assertThatThrownBy(() -> service.view(token)).isInstanceOf(OfficeException.class);

        when(documents.findById("doc-1")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.view(token)).isInstanceOf(OfficeException.class);
    }

    @Test
    void sendEmailUsesTheAnonymousMagicLinkForNonConfidentialDocumentsAndTheAuthenticatedLinkForConfidentialOnes() {
        User recipient = new User();
        recipient.setId("user-1");
        recipient.setEmail("user1@example.test");
        when(userRepository.findById("user-1")).thenReturn(Optional.of(recipient));

        NotificationEvent nonConfidential = new NotificationEvent("user-1", "sender-1",
                NotificationType.OFFICE_ISSUED, "Văn bản mới", "Nội dung", "/office/documents/doc-1", null, null, null,
                new EmailInstruction(EmailType.OFFICE_DOCUMENT, null, null, "Văn bản mới", null, "doc-1", false));
        delivery.sendEmail(nonConfidential);
        verify(emailService).sendOfficeEmail(eq("user1@example.test"), eq("Văn bản mới"), eq("Nội dung"),
                startsWith("/o/view/"));

        NotificationEvent confidential = new NotificationEvent("user-1", "sender-1",
                NotificationType.OFFICE_ISSUED, "Văn bản mật", "Nội dung", "/office/documents/doc-2", null, null, null,
                new EmailInstruction(EmailType.OFFICE_DOCUMENT, null, null, "Văn bản mật", null, "doc-2", true));
        delivery.sendEmail(confidential);
        verify(emailService).sendOfficeEmail(eq("user1@example.test"), eq("Văn bản mật"), eq("Nội dung"),
                eq("/office/documents/doc-2"));
    }
}
