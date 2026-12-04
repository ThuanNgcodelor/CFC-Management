package com.cfc.system.office;

import com.cfc.system.account.entity.User;
import com.cfc.system.account.entity.UserAppPermission;
import com.cfc.system.account.enums.AppPermission;
import com.cfc.system.account.enums.RoleEnum;
import com.cfc.system.account.enums.UserStatus;
import com.cfc.system.account.repository.UserAppPermissionRepository;
import com.cfc.system.account.repository.UserRepository;
import com.cfc.system.account.service.AppAccessService;
import com.cfc.system.notification.dto.NotificationResponse;
import com.cfc.system.notification.event.NotificationDelivery;
import com.cfc.system.notification.event.NotificationEvent;
import com.cfc.system.office.api.OfficeConfigDtos.*;
import com.cfc.system.office.api.OfficeDocumentDtos.*;
import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.api.OfficeTaskReportDtos.TaskReportRow;
import com.cfc.system.office.entity.OfficeTypes.*;
import com.cfc.system.office.service.*;
import com.cfc.system.office.service.OfficeDocumentQueries.Queue;
import com.cfc.system.platform.outbox.NotificationOutboxDispatcher;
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
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/** Business rules against the real Flyway schema. */
@SpringBootTest(classes = OfficeFlowTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=jdbc:h2:mem:office_flow;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=update", "spring.jpa.show-sql=false", "spring.flyway.enabled=true",
        "spring.jpa.properties.hibernate.show_sql=false",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.hbm2ddl.schema_filter_provider=com.cfc.system.config.LegacySchemaFilterProvider"})
class OfficeFlowTest {

    @TempDir static Path fileRoot;

    @DynamicPropertySource
    static void files(DynamicPropertyRegistry registry) {
        registry.add("cfc.files.root", () -> fileRoot.toString());
    }

    @Autowired
    OfficeConfigService config;
    @Autowired
    OfficeDocumentService documents;
    @Autowired
    OfficeDetailService details;
    @Autowired
    OfficeWorkflowService workflow;
    @Autowired
    OfficeDelegationService delegations;
    @Autowired OfficeInteractionService interactions;
    @Autowired OfficeLifecycleService lifecycle;
    @Autowired OfficeTaskReportService taskReport;
    @Autowired OfficeAttachmentService attachments;
    @Autowired OfficeCaptureService captures;
    @Autowired NotificationOutboxDispatcher dispatcher;
    @Autowired NotificationDelivery delivery;
    @Autowired UserRepository users;
    @Autowired UserAppPermissionRepository grants;
    @Autowired JdbcTemplate jdbc;

    User admin, director, deputy, clerk, member, outsider, stranger;
    String root, child, type;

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
        reset(delivery);
        admin = user("admin", RoleEnum.ADMIN);
        director = user("director", RoleEnum.EMPLOYEE, AppPermission.OFFICE_USER);
        deputy = user("deputy", RoleEnum.EMPLOYEE, AppPermission.OFFICE_USER);
        clerk = user("clerk", RoleEnum.EMPLOYEE, AppPermission.OFFICE_USER, AppPermission.OFFICE_CLERK);
        member = user("member", RoleEnum.EMPLOYEE, AppPermission.OFFICE_USER);
        outsider = user("outsider", RoleEnum.EMPLOYEE, AppPermission.OFFICE_USER);
        stranger = user("stranger", RoleEnum.MANAGER);
        root = config.saveStorage(admin, null, new StorageRequest("VP CFC", null, true, null, null)).id();
        child = config.saveStorage(admin, null, new StorageRequest("Phòng Tổ chức", root, true, null, null)).id();
        type = config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.DOCUMENT_TYPE, "Công văn", true, null, false, null, true, null, null)).id();
        config.replaceMembers(admin, root, new MembersRequest(List.of(
                new MemberRequest(clerk.getId(), AccessLevel.MANAGE), new MemberRequest(member.getId(), AccessLevel.VIEW))));
    }

    @Test
    void defaultApproverIsForcedAndApprovalOpinionIsOnlyAComment() {
        policy(director);
        String id = draft(deputy, List.of(), false);
        workflow.submit(clerk, id, version(clerk, id));

        assertThat(details.detail(clerk, id).approver().id()).isEqualTo(director.getId());
        assertThat(awaiting(director)).containsExactly(id);
        assertThat(canView(outsider, id)).isFalse();

        // mentionUserIds bị bỏ qua: ý kiến duyệt không gắn người, chỉ thành bình luận.
        workflow.approve(director, id, new DecisionRequest(version(director, id), "Nhờ xem giúp", List.of(outsider.getId())));

        DocumentDetail detail = details.detail(clerk, id);
        assertThat(detail.status()).isEqualTo(Status.ISSUED);
        assertThat(detail.issueDate()).isNotNull();
        assertThat(detail.participants()).noneMatch(row -> row.source() == ParticipantSource.APPROVAL_MENTION);
        assertThat(canView(outsider, id)).isFalse();
        assertThat(interactions.comments(clerk, id, 0, 20).content()).hasSize(1);
        assertThat(outbox("OFFICE_MENTIONED")).isEmpty();
        assertThat(outbox("OFFICE_APPROVED")).containsExactly(clerk.getId());
    }

    @Test
    void withoutDefaultTheClerkMustChooseSomeoneElse() {
        String id = draft(null, List.of(), false);
        assertThatThrownBy(() -> workflow.submit(clerk, id, version(clerk, id))).hasMessageContaining("chọn người duyệt");
        String self = draft(clerk, List.of(), false);
        assertThatThrownBy(() -> workflow.submit(clerk, self, version(clerk, self))).hasMessageContaining("tự chọn mình");
        String chosen = draft(deputy, List.of(), false);
        workflow.submit(clerk, chosen, version(clerk, chosen));
        assertThat(awaiting(deputy)).containsExactly(chosen);
    }

    @Test
    void mostSpecificPolicyWins() {
        policy(director);
        config.savePolicy(admin, new PolicyRequest(null, type, deputy.getId()));
        assertThat(config.defaultApprover(root, type)).contains(deputy.getId());
        config.savePolicy(admin, new PolicyRequest(root, null, member.getId()));
        assertThat(config.defaultApprover(root, type)).contains(member.getId());
        config.savePolicy(admin, new PolicyRequest(root, type, outsider.getId()));
        assertThat(config.defaultApprover(root, type)).contains(outsider.getId());
        config.savePolicy(admin, new PolicyRequest(root, type, null));
        assertThat(config.defaultApprover(root, type)).contains(member.getId());
    }

    @Test
    void delegateDecidesOnlyInsideTheDateRangeAndIsRecordedOnBehalf() {
        policy(director);
        LocalDate today = OfficeAccess.today();
        delegations.create(director, new DelegationRequest(null, member.getId(), today.plusDays(1), today.plusDays(2), null));
        String id = submitted();
        assertThat(awaiting(member)).isEmpty();
        assertThatThrownBy(() -> approve(member, id)).isInstanceOf(OfficeException.class);

        String current = delegations.create(director, new DelegationRequest(null, deputy.getId(), today, today, "Đi công tác")).id();
        assertThat(awaiting(deputy)).containsExactly(id);
        delegations.revoke(director, current);
        assertThat(awaiting(deputy)).isEmpty();
        delegations.create(director, new DelegationRequest(null, deputy.getId(), today, today, null));
        approve(deputy, id);

        assertThat(details.detail(clerk, id).events()).anyMatch(event -> event.action().equals("APPROVED")
                && event.actor().id().equals(deputy.getId()) && event.onBehalfOf().id().equals(director.getId()));
    }

    @Test
    void delegationsNeitherOverlapNorChainNorCanBeForged() {
        policy(director);
        LocalDate today = OfficeAccess.today();
        delegations.create(director, new DelegationRequest(null, deputy.getId(), today, today.plusDays(5), null));
        assertThatThrownBy(() -> delegations.create(director,
                new DelegationRequest(null, member.getId(), today.plusDays(5), today.plusDays(6), null)))
                .hasMessageContaining("ủy quyền khác");
        delegations.create(deputy, new DelegationRequest(null, outsider.getId(), today, today, null));
        assertThatThrownBy(() -> delegations.create(member,
                new DelegationRequest(director.getId(), member.getId(), today.plusDays(9), today.plusDays(9), null)))
                .isInstanceOf(OfficeException.class);
        String id = submitted();
        assertThat(awaiting(deputy)).containsExactly(id);
        assertThat(awaiting(outsider)).isEmpty();
    }

    @Test
    void simultaneousDecisionsHaveExactlyOneWinner() throws Exception {
        policy(director);
        LocalDate today = OfficeAccess.today();
        delegations.create(director, new DelegationRequest(null, deputy.getId(), today, today, null));
        String id = submitted();
        long version = version(director, id);
        List<Callable<String>> attempts = List.of(
                () -> attempt(() -> workflow.approve(director, id, new DecisionRequest(version, null, List.of()))),
                () -> attempt(() -> workflow.reject(deputy, id, new DecisionRequest(version, "Sai số", List.of()))));
        List<String> outcomes = new ArrayList<>();
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (var future : pool.invokeAll(attempts)) {
                outcomes.add(future.get());
            }
        }
        assertThat(outcomes).containsExactlyInAnyOrder("OK", "CONFLICT");
        assertThat(details.detail(clerk, id).events()).filteredOn(event ->
                event.action().equals("APPROVED") || event.action().equals("REJECTED")).hasSize(1);
    }

    @Test
    void lateDelegateIsToldAlreadyHandledAndRejectingDelegateKeepsAccess() {
        policy(director);
        LocalDate today = OfficeAccess.today();
        delegations.create(director, new DelegationRequest(null, deputy.getId(), today, today, null));
        String first = submitted();
        workflow.reject(director, first, new DecisionRequest(version(director, first), "Sai số", null));
        long stale = version(clerk, first);
        assertThat(attempt(() -> workflow.approve(deputy, first, new DecisionRequest(stale, null, null)))).isEqualTo("CONFLICT");
        assertThat(attempt(() -> workflow.approve(outsider, first, new DecisionRequest(stale, null, null)))).isEqualTo("NOT_FOUND");

        String second = submitted();
        workflow.reject(deputy, second, new DecisionRequest(version(deputy, second), "Thiếu chữ ký", null));
        assertThat(canView(deputy, second)).isTrue();
    }

    @Test
    void issuedDocumentsCannotBeEditedOrDecidedAgain() {
        policy(director);
        String id = submitted();
        approve(director, id);
        long version = version(clerk, id);
        assertThatThrownBy(() -> documents.update(clerk, id, request(null, List.of(), false, version))).isInstanceOf(OfficeException.class);
        assertThatThrownBy(() -> approve(director, id)).hasMessageContaining("đã được xử lý");
        assertThatThrownBy(() -> attachments.upload(clerk, id, List.of(pdf("a.pdf")))).isInstanceOf(OfficeException.class);
        workflow.revoke(clerk, id, new DecisionRequest(version, "Ban hành nhầm", null));
        assertThat(details.detail(member, id).status()).isEqualTo(Status.REVOKED);
    }

    @Test
    void rejectionNeedsAReasonAndAllowsResubmitting() {
        policy(director);
        String id = submitted();
        assertThatThrownBy(() -> workflow.reject(director, id, new DecisionRequest(version(director, id), " ", null)))
                .hasMessageContaining("lý do");
        workflow.reject(director, id, new DecisionRequest(version(director, id), "Thiếu phụ lục", null));
        workflow.submit(clerk, id, version(clerk, id));
        workflow.withdraw(clerk, id, version(clerk, id));
        workflow.submit(clerk, id, version(clerk, id));
        assertThat(awaiting(director)).containsExactly(id);
        assertThat(outbox("OFFICE_APPROVAL_REQUESTED")).hasSize(3);
    }

    @Test
    void everyDocumentInTheListCanBeOpenedAndNoOtherCan() {
        policy(director);
        List<String> all = new ArrayList<>();
        for (boolean confidential : new boolean[]{false, true}) {
            all.add(draft(null, List.of(outsider.getId()), confidential));
            String pending = draft(null, List.of(outsider.getId()), confidential);
            workflow.submit(clerk, pending, version(clerk, pending));
            all.add(pending);
            String issued = draft(null, List.of(outsider.getId()), confidential);
            workflow.submit(clerk, issued, version(clerk, issued));
            approve(director, issued);
            all.add(issued);
        }
        for (User viewer : List.of(admin, director, deputy, clerk, member, outsider)) {
            List<String> listed = list(viewer, Queue.ALL);
            for (String id : all) {
                assertThat(canView(viewer, id)).as(viewer.getFullName() + " " + id).isEqualTo(listed.contains(id));
            }
        }
        assertThat(list(admin, Queue.ALL)).hasSize(6);
        // Thành viên kho: chỉ bản đã ban hành và không bảo mật.
        assertThat(list(member, Queue.ALL)).containsExactly(all.get(2));
        // Người nhận: chỉ bản đã ban hành, kể cả bảo mật.
        assertThat(list(outsider, Queue.ALL)).containsExactlyInAnyOrder(all.get(2), all.get(5));
        assertThat(list(deputy, Queue.ALL)).isEmpty();
    }

    @Test
    void confidentialDocumentsStayHiddenFromOtherManagersOfTheStorage() {
        User otherClerk = user("other-clerk", RoleEnum.EMPLOYEE, AppPermission.OFFICE_CLERK);
        config.replaceMembers(admin, child, new MembersRequest(List.of(new MemberRequest(otherClerk.getId(), AccessLevel.MANAGE))));
        String open = documents.create(clerk, request(null, List.of(), false, null, child));
        String secret = documents.create(clerk, request(null, List.of(), true, null, child));
        assertThat(list(otherClerk, Queue.ALL)).containsExactly(open);
        assertThat(canView(otherClerk, secret)).isFalse();
        assertThatThrownBy(() -> documents.create(otherClerk, request(null, List.of(), false, null, root)))
                .isInstanceOf(OfficeException.class);
    }

    @Test
    void archiveAndUnarchiveHideAndRestoreListVisibilityWithoutAffectingDetail() {
        policy(director);
        String id = submitted();
        approve(director, id);
        assertThat(list(clerk, Queue.ALL)).contains(id);

        lifecycle.archive(clerk, id, version(clerk, id));
        assertThat(list(clerk, Queue.ALL)).doesNotContain(id);
        assertThat(list(clerk, Queue.ARCHIVED)).containsExactly(id);
        assertThat(canView(clerk, id)).isTrue();
        assertThat(details.detail(clerk, id).archived()).isTrue();

        lifecycle.unarchive(clerk, id, version(clerk, id));
        assertThat(list(clerk, Queue.ALL)).contains(id);
        assertThat(list(clerk, Queue.ARCHIVED)).isEmpty();
    }

    @Test
    void trashingADraftPurgesItButTrashingAnIssuedDocumentOnlySoftDeletesAndCanBeRestored() {
        policy(director);
        String draftId = draft(null, List.of(), false);
        lifecycle.trash(clerk, draftId, version(clerk, draftId));
        assertThat(canView(clerk, draftId)).isFalse();

        String issuedId = submitted();
        approve(director, issuedId);
        lifecycle.trash(clerk, issuedId, version(clerk, issuedId));
        assertThat(list(clerk, Queue.ALL)).doesNotContain(issuedId);
        assertThat(list(clerk, Queue.TRASH)).containsExactly(issuedId);
        assertThat(details.detail(clerk, issuedId).deletedAt()).isNotNull();
        assertThat(details.detail(clerk, issuedId).status()).isEqualTo(Status.ISSUED);

        lifecycle.restore(clerk, issuedId, version(clerk, issuedId));
        assertThat(list(clerk, Queue.ALL)).contains(issuedId);
        assertThat(list(clerk, Queue.TRASH)).isEmpty();
    }

    @Test
    void expiredQueueOnlyListsIssuedDocumentsPastTheirExpiryDate() {
        policy(director);
        String expired = documents.create(clerk, new DocumentRequest(Kind.INCOMING, type, root, null, "Hết hạn",
                "02/CV", null, "Sở A", null, null, null, null, null, null, null, null, "Nội dung", null, null,
                LocalDate.now().minusDays(1), false, false, false, director.getId(), List.of(), List.of(), null));
        workflow.submit(clerk, expired, version(clerk, expired));
        approve(director, expired);
        String current = submitted();
        approve(director, current);

        assertThat(list(clerk, Queue.EXPIRED)).containsExactly(expired);
    }

    @Test
    void contentGroupTreeRejectsCyclesAndRestrictedFolderHidesDocumentsFromNonMembers() {
        String parent = config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.CONTENT_GROUP,
                "Nhóm cha", true, null, false, null, true, null, null)).id();
        CatalogResponse childGroup = config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.CONTENT_GROUP,
                "Nhóm con", true, parent, true, null, true, null, null));
        assertThatThrownBy(() -> config.saveCatalog(admin, parent, new CatalogRequest(CatalogCategory.CONTENT_GROUP,
                "Nhóm cha", true, childGroup.id(), false, null, true, null, 0L))).isInstanceOf(OfficeException.class);

        config.replaceCatalogMembers(admin, childGroup.id(), new CatalogMembersRequest(List.of(
                new CatalogMemberRequest(member.getId()))));

        String id = documents.create(clerk, new DocumentRequest(Kind.INCOMING, type, root, childGroup.id(),
                "Tài liệu nhóm hạn chế", "03/CV", null, "Sở A", null, null, null, null, null, null, null, null,
                "Nội dung", null, null, null, false, false, false, director.getId(), List.of(), List.of(), null));
        workflow.submit(admin, id, version(admin, id));
        approve(director, id);

        assertThat(canView(member, id)).isTrue();
        assertThat(canView(outsider, id)).isFalse();
    }

    @Test
    void senderGroupCatalogIsSeparateFromContentGroupAndFiltersTheList() {
        String senderGroup = config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.SENDER_GROUP,
                "Chi nhánh A", true, null, false, null, true, null, null)).id();
        String id = documents.create(clerk, new DocumentRequest(Kind.INCOMING, type, root, null, "Văn bản chi nhánh A",
                "04/CV", null, "Sở A", null, senderGroup, null, null, null, null, null, null, "Nội dung", null, null, null,
                false, false, false, null, List.of(), List.of(), null));
        String other = draft(null, List.of(), false);

        assertThat(details.detail(clerk, id).senderGroupId()).isEqualTo(senderGroup);
        assertThat(documents.list(clerk, Queue.ALL, null, null, null, null, null, senderGroup, null, null, null, 0, 100)
                .content().stream().map(DocumentRow::id).toList()).containsExactly(id);
        assertThat(other).isNotBlank();
    }

    @Test
    void listFiltersByCalendarDateFallingBackFromIssueDateToExpiryDate() {
        LocalDate inRange = LocalDate.of(2026, 6, 15);
        LocalDate outOfRange = LocalDate.of(2026, 7, 1);
        String withIssueDate = documents.create(clerk, new DocumentRequest(Kind.INCOMING, type, root, null,
                "Có ngày ban hành", "02/CV", null, "Sở A", null, null, null, null, null, null, null, null, "Nội dung",
                inRange, null, null, false, false, false, null, List.of(), List.of(), null));
        String withOnlyExpiry = documents.create(clerk, new DocumentRequest(Kind.INCOMING, type, root, null,
                "Chỉ có hạn dùng", "03/CV", null, "Sở A", null, null, null, null, null, null, null, null, "Nội dung",
                null, null, inRange, false, false, false, null, List.of(), List.of(), null));
        String outside = documents.create(clerk, new DocumentRequest(Kind.INCOMING, type, root, null,
                "Ngoài khoảng", "04/CV", null, "Sở A", null, null, null, null, null, null, null, null, "Nội dung",
                outOfRange, null, null, false, false, false, null, List.of(), List.of(), null));

        List<String> ids = documents.list(clerk, Queue.ALL, null, null, null, null, null, null, null,
                        LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), 0, 100)
                .content().stream().map(DocumentRow::id).toList();

        assertThat(ids).contains(withIssueDate, withOnlyExpiry).doesNotContain(outside);
    }

    @Test
    void documentNumberStaysManualUnlessTypeHasATemplate() {
        // Mặc định tắt: type có sẵn (tạo trong setUp) không có numberingTemplate.
        String id = draft(null, List.of(), false);
        assertThat(documents.list(clerk, Queue.ALL, null, null, null, null, null, null, null, null, null, 0, 100).content()
                .stream().filter(row -> row.id().equals(id)).findFirst().get().documentNumber()).isEqualTo("01/CV");
    }

    @Test
    void numberingTemplateGeneratesAndIncrementsPerBookWhenEnabled() {
        CatalogResponse numberedType = config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.DOCUMENT_TYPE,
                "Quyết định", true, null, false, "QD-{counter}/{year}-{publisher}", false, null, null));
        config.saveStorage(admin, root, new StorageRequest("VP CFC", null, true, "CFC", 0L));
        BookResponse book = config.saveBook(admin, null, new BookRequest(root, numberedType.id(), "Sổ quyết định 2026", true, null));

        String firstId = documents.create(clerk, new DocumentRequest(Kind.INCOMING, numberedType.id(), root, null,
                "Quyết định 1", "tự gõ bị bỏ qua", book.id(), "Sở A", null, null, null, null, null, null, null, null,
                "Nội dung", LocalDate.of(2026, 1, 15), null, null, false, false, false, null, List.of(), List.of(), null));
        String secondId = documents.create(clerk, new DocumentRequest(Kind.INCOMING, numberedType.id(), root, null,
                "Quyết định 2", null, book.id(), "Sở A", null, null, null, null, null, null, null, null,
                "Nội dung", LocalDate.of(2026, 1, 16), null, null, false, false, false, null, List.of(), List.of(), null));

        assertThat(details.detail(clerk, firstId).documentNumber()).isEqualTo("QD-1/2026-CFC");
        assertThat(details.detail(clerk, firstId).bookName()).isEqualTo("Sổ quyết định 2026");
        assertThat(details.detail(clerk, secondId).documentNumber()).isEqualTo("QD-2/2026-CFC");
    }

    @Test
    void manualOverrideAllowedLetsClerkKeepTheirOwnNumberWhileStillAdvancingTheCounter() {
        CatalogResponse numberedType = config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.DOCUMENT_TYPE,
                "Thông báo", true, null, false, "TB-{counter}/{year}", true, null, null));
        BookResponse book = config.saveBook(admin, null, new BookRequest(root, numberedType.id(), "Sổ thông báo", true, null));

        String overridden = documents.create(clerk, new DocumentRequest(Kind.INCOMING, numberedType.id(), root, null,
                "Thông báo A", "TB-số-riêng", book.id(), "Sở A", null, null, null, null, null, null, null, null,
                "Nội dung", null, null, null, false, false, false, null, List.of(), List.of(), null));
        String generated = documents.create(clerk, new DocumentRequest(Kind.INCOMING, numberedType.id(), root, null,
                "Thông báo B", null, book.id(), "Sở A", null, null, null, null, null, null, null, null,
                "Nội dung", null, null, null, false, false, false, null, List.of(), List.of(), null));

        assertThat(details.detail(clerk, overridden).documentNumber()).isEqualTo("TB-số-riêng");
        assertThat(details.detail(clerk, generated).documentNumber()).isEqualTo("TB-2/" + LocalDate.now().getYear());
    }

    @Test
    void captureSessionPromotesConfirmedPhotosIntoRealAttachments() throws Exception {
        String id = draft(null, List.of(), false);

        var opened = captures.open(clerk, id);
        assertThat(opened.documentId()).isEqualTo(id);
        assertThat(opened.images()).isEmpty();

        var reopened = captures.open(clerk, id);
        assertThat(reopened.id()).isEqualTo(opened.id());

        var afterUpload = captures.upload(clerk, opened.id(), java.util.UUID.randomUUID().toString(), jpg());
        assertThat(afterUpload.images()).hasSize(1);
        assertThat(details.detail(clerk, id).attachments()).isEmpty();

        String imageId = afterUpload.images().get(0).id();
        var afterConfirm = captures.confirm(clerk, opened.id(), List.of(imageId));
        assertThat(afterConfirm.images()).isEmpty();
        assertThat(details.detail(clerk, id).attachments()).hasSize(1);

        assertThatThrownBy(() -> captures.get(outsider, opened.id())).isInstanceOf(OfficeException.class);
    }

    private static MockMultipartFile jpg() throws java.io.IOException {
        var image = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var output = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "jpg", output);
        return new MockMultipartFile("file", "scan.jpg", "image/jpeg", output.toByteArray());
    }

    @Test
    void onlyPeopleGrantedOfficeCanBeTagged() {
        assertThatThrownBy(() -> draft(null, List.of(stranger.getId()), false)).hasMessageContaining("chưa được cấp quyền Office");
        policy(director);
        String id = submitted();
        approve(director, id);
        assertThatThrownBy(() -> tag(member, id, outsider)).isInstanceOf(OfficeException.class);
        tag(director, id, outsider);
        tag(clerk, id, deputy);
        assertThat(canView(outsider, id)).isTrue();
        assertThat(outbox("OFFICE_PARTICIPANT_ADDED")).containsExactlyInAnyOrder(outsider.getId(), deputy.getId());
    }

    @Test
    void discussionMentionsDoNotGrantAccess() {
        policy(director);
        String id = submitted();
        approve(director, id);
        assertThatThrownBy(() -> interactions.comment(member, id, new CommentRequest("@outsider", List.of(outsider.getId()))))
                .hasMessageContaining("chưa được xem");
        interactions.comment(member, id, new CommentRequest("Nhờ văn thư xem lại", List.of(clerk.getId())));
        assertThat(interactions.comments(clerk, id, 0, 20).content()).hasSize(1);
        assertThatThrownBy(() -> interactions.comments(outsider, id, 0, 20)).isInstanceOf(OfficeException.class);
    }

    @Test
    void tasksAreAssignedByTaggersAndClosedByTheAssignee() {
        policy(director);
        String id = submitted();
        approve(director, id);
        interactions.createTask(director, id,
                new TaskRequest("Soạn trả lời", outsider.getId(), null, null, null, null, null, null));
        String task = details.detail(outsider, id).tasks().getFirst().id();
        assertThatThrownBy(() -> interactions.setTaskDone(member, id, task, true)).isInstanceOf(OfficeException.class);
        interactions.setTaskDone(outsider, id, task, true);
        assertThat(details.detail(clerk, id).tasks().getFirst().done()).isTrue();
        assertThat(outbox("OFFICE_TASK_ASSIGNED")).containsExactly(outsider.getId());
    }

    @Test
    void departmentHeadBecomesFollowerWhenTaskAssignedToDepartment() {
        policy(director);
        String departmentId = config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.DEPARTMENT_IN_CHARGE,
                "P.Kỹ thuật", true, null, false, null, true, deputy.getId(), null)).id();
        String id = submitted();
        approve(director, id);
        assertThat(canView(deputy, id)).isFalse();

        interactions.createTask(clerk, id, new TaskRequest("Soạn trả lời", outsider.getId(), null,
                TaskPriority.HIGH, departmentId, null, 20, "Ghi chú"));

        assertThat(canView(deputy, id)).isTrue();
        DocumentDetail detail = details.detail(clerk, id);
        assertThat(detail.participants()).anyMatch(row -> row.person().id().equals(deputy.getId())
                && row.role() == ParticipantRole.FOLLOWER && row.source() == ParticipantSource.TASK);
        TaskResponse task = detail.tasks().getFirst();
        assertThat(task.departmentName()).isEqualTo("P.Kỹ thuật");
        assertThat(task.departmentHead().id()).isEqualTo(deputy.getId());
        assertThat(task.priority()).isEqualTo(TaskPriority.HIGH);
        assertThat(task.status()).isEqualTo("IN_PROGRESS");
    }

    @Test
    void catalogWithoutHeadUserIdForDepartmentInChargeIsRejected() {
        assertThatThrownBy(() -> config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.DEPARTMENT_IN_CHARGE,
                "P.TCHC", true, null, false, null, true, null, null))).hasMessageContaining("trưởng phòng");

        CatalogResponse saved = config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.DEPARTMENT_IN_CHARGE,
                "P.TCHC", true, null, false, null, true, member.getId(), null));
        assertThat(saved.head().id()).isEqualTo(member.getId());
    }

    @Test
    void updateTaskUpdatesProgressAndAutoCompletesAt100AndRejectsStaleRowVersion() {
        policy(director);
        String id = submitted();
        approve(director, id);
        interactions.createTask(director, id,
                new TaskRequest("Soạn trả lời", outsider.getId(), null, null, null, null, null, null));
        TaskResponse task = details.detail(clerk, id).tasks().getFirst();

        interactions.updateTask(outsider, id, task.id(),
                new TaskUpdateRequest(task.rowVersion(), TaskPriority.LOW, null, null, 40, "Đang làm"));
        TaskResponse afterUpdate = details.detail(clerk, id).tasks().getFirst();
        assertThat(afterUpdate.progressPercent()).isEqualTo(40);
        assertThat(afterUpdate.status()).isEqualTo("IN_PROGRESS");
        assertThat(afterUpdate.done()).isFalse();

        assertThatThrownBy(() -> interactions.updateTask(outsider, id, task.id(),
                new TaskUpdateRequest(task.rowVersion(), TaskPriority.LOW, null, null, 50, null)))
                .hasMessageContaining("tải lại");

        interactions.updateTask(outsider, id, task.id(),
                new TaskUpdateRequest(afterUpdate.rowVersion(), TaskPriority.LOW, null, null, 100, null));
        TaskResponse done = details.detail(clerk, id).tasks().getFirst();
        assertThat(done.progressPercent()).isEqualTo(100);
        assertThat(done.status()).isEqualTo("DONE");
        assertThat(done.done()).isTrue();

        assertThatThrownBy(() -> interactions.updateTask(member, id, task.id(),
                new TaskUpdateRequest(done.rowVersion(), TaskPriority.LOW, null, null, 10, null)))
                .isInstanceOf(OfficeException.class);
    }

    @Test
    void taskReportRespectsTheViewersVisibilityScope() {
        policy(director);
        String departmentId = config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.DEPARTMENT_IN_CHARGE,
                "P.Kỹ thuật", true, null, false, null, true, director.getId(), null)).id();
        String id = submitted();
        approve(director, id);
        LocalDate today = OfficeAccess.today();
        interactions.createTask(clerk, id, new TaskRequest("Soạn trả lời", outsider.getId(), null, null,
                departmentId, today, 10, null));

        // Thành viên kho thấy được văn bản đã ban hành nên thấy luôn công việc của nó trong báo cáo.
        assertThat(taskReport.report(member, today.getYear(), today.getMonthValue(), null, null, 0, 20).content())
                .extracting(TaskReportRow::documentId).containsExactly(id);
        // Người ngoài không có quyền xem văn bản này thì báo cáo cũng không được lộ ra.
        assertThat(taskReport.report(stranger, today.getYear(), today.getMonthValue(), null, null, 0, 20).content())
                .isEmpty();
        assertThat(taskReport.report(clerk, today.getYear(), today.getMonthValue(), departmentId, outsider.getId(), 0, 20)
                .content()).hasSize(1);
        assertThat(taskReport.report(clerk, today.getYear() - 1, today.getMonthValue(), null, null, 0, 20).content())
                .isEmpty();
    }

    @Test
    void attachmentsAreCheckedByContentAndProtectedByDocumentAccess() throws Exception {
        String id = draft(null, List.of(), false);
        assertThatThrownBy(() -> attachments.upload(clerk, id, List.of(
                new MockMultipartFile("files", "virus.pdf", "application/pdf", "MZ-not-a-pdf".getBytes(StandardCharsets.UTF_8)))))
                .hasMessageContaining("định dạng");
        assertThatThrownBy(() -> attachments.upload(clerk, id, List.of(
                new MockMultipartFile("files", "page.html", "text/html", "<script>".getBytes(StandardCharsets.UTF_8)))))
                .hasMessageContaining("định dạng");
        attachments.upload(clerk, id, List.of(pdf("../../Công văn.pdf"), pdf("b.pdf")));
        var files = details.detail(clerk, id).attachments();
        assertThat(files).extracting(AttachmentResponse::fileName).containsExactlyInAnyOrder("Công văn.pdf", "b.pdf");
        var opened = attachments.open(clerk, id, files.getFirst().id(), true);
        assertThat(Files.readString(opened.path())).startsWith("%PDF");
        assertThat(opened.path().toRealPath()).startsWith(fileRoot.toRealPath());
        assertThatThrownBy(() -> attachments.open(outsider, id, files.getFirst().id(), false))
                .isInstanceOfSatisfying(OfficeException.class, error -> assertThat(error.status()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> attachments.upload(clerk, id, java.util.Collections.nCopies(19, pdf("c.pdf"))))
                .hasMessageContaining("tối đa");
        attachments.remove(clerk, id, files.getFirst().id());
        assertThat(details.detail(clerk, id).attachments()).hasSize(1);
    }

    @Test
    void personalFlagsAreIdempotentAndQueuesWork() {
        String id = draft(null, List.of(), false);
        details.recordView(clerk, id);
        details.recordView(clerk, id);
        details.setFavorite(clerk, id, true);
        details.setFavorite(clerk, id, true);
        assertThat(list(clerk, Queue.FAVORITES)).containsExactly(id);
        assertThat(list(clerk, Queue.CREATED_BY_ME)).containsExactly(id);
        assertThat(details.detail(clerk, id).viewers()).hasSize(1);
        details.setFavorite(clerk, id, false);
        assertThat(list(clerk, Queue.FAVORITES)).isEmpty();
        assertThat(documents.list(clerk, Queue.ALL, root, null, null, null, null, null, "100%", null, null, 0, 20).content()).isEmpty();
        assertThat(documents.list(clerk, Queue.ALL, root, Kind.INCOMING, Status.DRAFT, type, null, null, "tiêu đề", null, null, 0, 20).content()).hasSize(1);
    }

    @Test
    void configurationIsForOfficeAdminsAndRejectsStorageCycles() {
        assertThatThrownBy(() -> config.saveStorage(clerk, null, new StorageRequest("X", null, true, null, null))).isInstanceOf(OfficeException.class);
        assertThatThrownBy(() -> config.savePolicy(director, new PolicyRequest(null, null, director.getId()))).isInstanceOf(OfficeException.class);
        long version = config.config(admin).storages().stream().filter(s -> s.id().equals(root)).findFirst().orElseThrow().rowVersion();
        assertThatThrownBy(() -> config.saveStorage(admin, root, new StorageRequest("VP", child, true, null, version))).hasMessageContaining("kho con");
        assertThatThrownBy(() -> config.saveStorage(admin, root, new StorageRequest("VP", null, true, null, version + 1))).hasMessageContaining("tải lại");
        assertThat(config.config(member).storages()).extracting(StorageResponse::id).containsExactlyInAnyOrder(root, child);
        assertThat(config.config(outsider).storages()).isEmpty();
    }

    @Test
    void staleVersionsAreRefused() {
        String id = draft(deputy, List.of(), false);
        long version = version(clerk, id);
        documents.update(clerk, id, request(deputy, List.of(), false, version));
        assertThatThrownBy(() -> documents.update(clerk, id, request(deputy, List.of(), false, version))).hasMessageContaining("tải lại");
        assertThatThrownBy(() -> workflow.submit(clerk, id, version)).hasMessageContaining("tải lại");
    }

    @Test
    void outboxRetriesUntilPersistedAndNeverRepeatsSideChannels() {
        policy(director);
        submitted();
        when(delivery.persist(any())).thenThrow(new IllegalStateException("database down"));
        dispatcher.dispatch();
        assertThat(jdbc.queryForObject("select attempts from plt_notification_outbox", Integer.class)).isEqualTo(1);
        verify(delivery, never()).sendEmail(any());

        due();
        reset(delivery);
        when(delivery.persist(any())).thenReturn(NotificationResponse.builder().id("n1").build());
        doThrow(new IllegalStateException("smtp down")).when(delivery).sendEmail(any());
        dispatcher.dispatch();
        verify(delivery).persist(any(NotificationEvent.class));
        verify(delivery).sendPush(any(), any());
        due();
        dispatcher.dispatch();
        verify(delivery, times(1)).persist(any());
        assertThat(jdbc.queryForObject("select status from plt_notification_outbox", String.class)).isEqualTo("DONE");
    }

    @Test
    void outboxGivesUpAsDeadAfterEightAttempts() {
        policy(director);
        submitted();
        when(delivery.persist(any())).thenThrow(new IllegalStateException("broken row"));
        for (int i = 0; i < 10; i++) {
            due();
            dispatcher.dispatch();
        }
        verify(delivery, times(8)).persist(any());
        assertThat(jdbc.queryForObject("select status from plt_notification_outbox", String.class)).isEqualTo("DEAD");
    }

    @Test
    void confidentialTitlesNeverReachNotifications() {
        policy(director);
        String id = draft(null, List.of(outsider.getId()), true);
        workflow.submit(clerk, id, version(clerk, id));
        workflow.approve(director, id, new DecisionRequest(version(director, id), "Nội dung mật", List.of()));
        assertThat(jdbc.queryForList("select message from plt_notification_outbox", String.class))
                .isNotEmpty().allMatch("Văn bản bảo mật"::equals);
    }

    private void due() {
        jdbc.update("update plt_notification_outbox set next_attempt_at = timestamp '2020-01-01 00:00:00'");
    }

    private String attempt(Runnable action) {
        try {
            action.run();
            return "OK";
        } catch (OfficeException exception) {
            return exception.status().name();
        }
    }

    private void approve(User actor, String id) {
        workflow.approve(actor, id, new DecisionRequest(version(admin, id), null, List.of()));
    }

    private void tag(User actor, String id, User person) {
        workflow.addPeople(actor, id, new ParticipantsRequest(ParticipantRole.RECIPIENT, List.of(person.getId())));
    }

    private void policy(User approver) {
        config.savePolicy(admin, new PolicyRequest(null, null, approver.getId()));
    }

    private String submitted() {
        String id = draft(null, List.of(), false);
        workflow.submit(clerk, id, version(clerk, id));
        return id;
    }

    private String draft(User approver, List<String> recipients, boolean confidential) {
        return documents.create(clerk, request(approver, recipients, confidential, null));
    }

    private DocumentRequest request(User approver, List<String> recipients, boolean confidential, Long version) {
        return request(approver, recipients, confidential, version, root);
    }

    private DocumentRequest request(User approver, List<String> recipients, boolean confidential, Long version, String storage) {
        return new DocumentRequest(Kind.INCOMING, type, storage, null, "Tiêu đề thử", "01/CV", null, "Sở A", null, null,
                null, null, null, null, null, null, "Nội dung", null, null, null, false, confidential, true,
                approver == null ? null : approver.getId(), recipients, List.of(), version);
    }

    private long version(User viewer, String id) {
        return details.detail(viewer, id).rowVersion();
    }

    private boolean canView(User viewer, String id) {
        try {
            details.detail(viewer, id);
            return true;
        } catch (OfficeException exception) {
            assertThat(exception.status()).isEqualTo(HttpStatus.NOT_FOUND);
            return false;
        }
    }

    private List<String> awaiting(User viewer) {
        return list(viewer, Queue.AWAITING_ME);
    }

    private List<String> list(User viewer, Queue queue) {
        return documents.list(viewer, queue, null, null, null, null, null, null, null, null, null, 0, 100).content().stream().map(DocumentRow::id).toList();
    }

    private List<String> outbox(String notificationType) {
        return jdbc.queryForList("select recipient_id from plt_notification_outbox where notification_type = ?", String.class, notificationType);
    }

    private static MockMultipartFile pdf(String name) {
        return new MockMultipartFile("files", name, "text/html", ("%PDF-1.7 " + name).getBytes(StandardCharsets.UTF_8));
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
