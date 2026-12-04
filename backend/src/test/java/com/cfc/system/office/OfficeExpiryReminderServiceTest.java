package com.cfc.system.office;

import com.cfc.system.account.entity.User;
import com.cfc.system.account.entity.UserAppPermission;
import com.cfc.system.account.enums.AppPermission;
import com.cfc.system.account.enums.RoleEnum;
import com.cfc.system.account.enums.UserStatus;
import com.cfc.system.account.repository.UserAppPermissionRepository;
import com.cfc.system.account.repository.UserRepository;
import com.cfc.system.account.service.AppAccessService;
import com.cfc.system.notification.event.NotificationDelivery;
import com.cfc.system.office.api.OfficeConfigDtos.*;
import com.cfc.system.office.api.OfficeDocumentDtos.*;
import com.cfc.system.office.entity.OfficeDocument;
import com.cfc.system.office.entity.OfficeTypes.*;
import com.cfc.system.office.repository.OfficeDocumentRepository;
import com.cfc.system.office.service.OfficeConfigService;
import com.cfc.system.office.service.OfficeDocumentService;
import com.cfc.system.office.service.OfficeExpiryReminderService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** OfficeExpiryReminderService: "sắp đến hạn / quá hạn hiệu lực" reminders, against the real Flyway schema. */
@SpringBootTest(classes = OfficeExpiryReminderServiceTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=jdbc:h2:mem:office_expiry_reminder;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=update", "spring.jpa.show-sql=false", "spring.flyway.enabled=true",
        "spring.jpa.properties.hibernate.show_sql=false",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.hbm2ddl.schema_filter_provider=com.cfc.system.config.LegacySchemaFilterProvider"})
class OfficeExpiryReminderServiceTest {

    @TempDir static Path fileRoot;

    @DynamicPropertySource
    static void files(DynamicPropertyRegistry registry) {
        registry.add("cfc.files.root", () -> fileRoot.toString());
    }

    @Autowired OfficeConfigService config;
    @Autowired OfficeDocumentService documents;
    @Autowired OfficeDocumentRepository documentRepository;
    @Autowired OfficeExpiryReminderService reminders;
    @Autowired UserRepository users;
    @Autowired UserAppPermissionRepository grants;
    @Autowired JdbcTemplate jdbc;

    User admin, clerk;
    String storage, type;

    @BeforeEach
    void setUp() {
        for (String table : List.of("ofc_audit_events", "ofc_favorites", "ofc_document_views", "ofc_tasks", "ofc_comments",
                "ofc_document_attachments", "plt_files", "ofc_document_participants",
                "ofc_capture_images", "ofc_capture_sessions", "ofc_documents", "ofc_document_books",
                "ofc_approval_delegations", "ofc_approval_policies", "ofc_catalog_members", "ofc_catalogs",
                "ofc_storage_members")) {
            jdbc.update("delete from " + table);
        }
        jdbc.update("update ofc_storages set parent_id = null");
        for (String table : List.of("ofc_storages", "plt_notification_outbox", "plt_user_app_permissions", "users")) {
            jdbc.update("delete from " + table);
        }
        admin = user("admin", RoleEnum.ADMIN);
        clerk = user("clerk", RoleEnum.EMPLOYEE, AppPermission.OFFICE_USER, AppPermission.OFFICE_CLERK);
        storage = config.saveStorage(admin, null, new StorageRequest("VP CFC", null, true, null, null)).id();
        type = config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.DOCUMENT_TYPE, "Công văn", true, null, false, null, true, null, null)).id();
        config.replaceMembers(admin, storage, new MembersRequest(List.of(new MemberRequest(clerk.getId(), AccessLevel.MANAGE))));
    }

    @Test
    void warnsOnceWithinWindowAndNeverAgain() {
        LocalDate today = LocalDate.now();
        issuedDocument(today.plusDays(2));

        int sent = reminders.sendDueReminders(today, 3);
        assertThat(sent).isEqualTo(1);
        assertThat(outbox("OFFICE_EXPIRING_SOON")).containsExactly(clerk.getId());

        jdbc.update("delete from plt_notification_outbox");
        int second = reminders.sendDueReminders(today, 3);
        assertThat(second).isZero();
        assertThat(outbox("OFFICE_EXPIRING_SOON")).isEmpty();
    }

    @Test
    void outsideTheWarnWindowIsNotNotifiedYet() {
        LocalDate today = LocalDate.now();
        issuedDocument(today.plusDays(10));

        int sent = reminders.sendDueReminders(today, 3);
        assertThat(sent).isZero();
        assertThat(outbox("OFFICE_EXPIRING_SOON")).isEmpty();
    }

    @Test
    void overdueFiresOnceAfterExpiry() {
        LocalDate today = LocalDate.now();
        issuedDocument(today.minusDays(1));

        int sent = reminders.sendDueReminders(today, 3);
        assertThat(sent).isEqualTo(1);
        assertThat(outbox("OFFICE_EXPIRED")).containsExactly(clerk.getId());

        jdbc.update("delete from plt_notification_outbox");
        int second = reminders.sendDueReminders(today, 3);
        assertThat(second).isZero();
        assertThat(outbox("OFFICE_EXPIRED")).isEmpty();
    }

    @Test
    void archivedDeletedAndDraftDocumentsAreExcluded() {
        LocalDate today = LocalDate.now();
        String archivedId = issuedDocument(today.plusDays(1));
        OfficeDocument archived = documentRepository.findById(archivedId).orElseThrow();
        archived.setArchived(true);
        documentRepository.save(archived);

        String deletedId = issuedDocument(today.plusDays(1));
        OfficeDocument deleted = documentRepository.findById(deletedId).orElseThrow();
        deleted.setDeletedAt(java.time.LocalDateTime.now());
        documentRepository.save(deleted);

        draftDocument(today.plusDays(1));

        int sent = reminders.sendDueReminders(today, 3);
        assertThat(sent).isZero();
        assertThat(jdbc.queryForObject("select count(*) from plt_notification_outbox", Integer.class)).isZero();
    }

    private String issuedDocument(LocalDate expiryDate) {
        String id = draftDocument(expiryDate);
        OfficeDocument document = documentRepository.findById(id).orElseThrow();
        document.setStatus(Status.ISSUED);
        document.setIssueDate(LocalDate.now());
        documentRepository.save(document);
        return id;
    }

    private String draftDocument(LocalDate expiryDate) {
        DocumentRequest request = new DocumentRequest(Kind.INCOMING, type, storage, null, "Tiêu đề thử", "01/CV", null,
                "Sở A", null, null, null, null, null, null, null, null, "Nội dung", null, null, expiryDate,
                false, false, true, clerk.getId(), List.of(), List.of(), null);
        return documents.create(clerk, request);
    }

    private List<String> outbox(String notificationType) {
        return jdbc.queryForList("select recipient_id from plt_notification_outbox where notification_type = ?",
                String.class, notificationType);
    }

    private User user(String name, RoleEnum role, AppPermission... permissions) {
        User user = new User();
        user.setEmail(name + "@example.test");
        user.setFullName(name);
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        User saved = users.save(user);
        for (AppPermission permission : permissions) {
            grants.save(new UserAppPermission(saved.getId(), permission, "test", java.time.LocalDateTime.now()));
        }
        return saved;
    }

    @Configuration
    @EnableAutoConfiguration
    @EntityScan(basePackages = {"com.cfc.system.account.entity", "com.cfc.system.office.entity", "com.cfc.system.platform"})
    @EnableJpaRepositories(basePackages = {"com.cfc.system.account.repository", "com.cfc.system.office.repository", "com.cfc.system.platform"})
    @ComponentScan(basePackages = {"com.cfc.system.office.service", "com.cfc.system.platform"})
    @Import(AppAccessService.class)
    static class Config {
        @Bean
        NotificationDelivery delivery() {
            return mock(NotificationDelivery.class);
        }

        @Bean
        SimpMessagingTemplate messaging() {
            return mock(SimpMessagingTemplate.class);
        }
    }
}
