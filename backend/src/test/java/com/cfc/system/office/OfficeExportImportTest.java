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
import com.cfc.system.office.api.OfficeException;
import com.cfc.system.office.entity.OfficeTypes.*;
import com.cfc.system.office.service.*;
import com.cfc.system.office.service.OfficeDocumentQueries.Queue;
import com.cfc.system.office.service.OfficeExportService.ExportFile;
import com.cfc.system.office.service.OfficeImportService.ImportResult;
import com.cfc.system.office.service.OfficeImportService.PreviewResult;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.apache.poi.ss.usermodel.WorkbookFactory.create;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** Export (Excel) and bulk-import (legacy PDFs) flows, against the real Flyway schema. */
@SpringBootTest(classes = OfficeExportImportTest.Config.class, webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=jdbc:h2:mem:office_export_import;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=update", "spring.jpa.show-sql=false", "spring.flyway.enabled=true",
        "spring.jpa.properties.hibernate.show_sql=false",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.jpa.properties.hibernate.hbm2ddl.schema_filter_provider=com.cfc.system.config.LegacySchemaFilterProvider"})
class OfficeExportImportTest {

    @TempDir static Path fileRoot;

    @DynamicPropertySource
    static void files(DynamicPropertyRegistry registry) {
        registry.add("cfc.files.root", () -> fileRoot.toString());
    }

    @Autowired OfficeConfigService config;
    @Autowired OfficeDocumentService documents;
    @Autowired OfficeExportService exportService;
    @Autowired OfficeImportService importService;
    @Autowired OfficeAttachmentService attachmentService;
    @Autowired UserRepository users;
    @Autowired UserAppPermissionRepository grants;
    @Autowired JdbcTemplate jdbc;

    User admin, clerk, member, outsider;
    String storageA, storageB, type;

    @BeforeEach
    void setUp() {
        for (String table : List.of("ofc_import_batch_rows", "ofc_import_batches", "ofc_audit_events", "ofc_favorites",
                "ofc_document_views", "ofc_tasks", "ofc_comments", "ofc_document_attachments", "plt_files",
                "ofc_document_participants", "ofc_documents", "ofc_approval_delegations", "ofc_approval_policies",
                "ofc_catalogs", "ofc_storage_members")) {
            jdbc.update("delete from " + table);
        }
        jdbc.update("update ofc_storages set parent_id = null");
        for (String table : List.of("ofc_storages", "plt_user_app_permissions", "users")) {
            jdbc.update("delete from " + table);
        }
        admin = user("admin", RoleEnum.ADMIN);
        clerk = user("clerk", RoleEnum.EMPLOYEE, AppPermission.OFFICE_USER, AppPermission.OFFICE_CLERK);
        member = user("member", RoleEnum.EMPLOYEE, AppPermission.OFFICE_USER);
        outsider = user("outsider", RoleEnum.EMPLOYEE, AppPermission.OFFICE_USER);
        storageA = config.saveStorage(admin, null, new StorageRequest("Kho A", null, true, null, null)).id();
        storageB = config.saveStorage(admin, null, new StorageRequest("Kho B", null, true, null, null)).id();
        type = config.saveCatalog(admin, null, new CatalogRequest(CatalogCategory.DOCUMENT_TYPE, "Công văn", true, null, false, null, true, null, null)).id();
        config.replaceMembers(admin, storageA, new MembersRequest(List.of(new MemberRequest(clerk.getId(), AccessLevel.MANAGE))));
    }

    @Test
    void exportByFilterOnlyIncludesWhatTheViewerCanSee() throws IOException {
        String visible = documents.create(clerk, request(storageA, "Văn bản A"));
        documents.create(admin, request(storageB, "Văn bản B"));

        ExportFile file = exportService.export(clerk, OfficeExportService.Mode.EXCEL, Queue.ALL, null, null, null, null, null, null, null, List.of());
        List<String> titles = readTitles(file.content());
        assertThat(titles).containsExactly("Văn bản A");

        ExportFile adminFile = exportService.export(admin, OfficeExportService.Mode.EXCEL, Queue.ALL, null, null, null, null, null, null, null, List.of());
        assertThat(readTitles(adminFile.content())).containsExactlyInAnyOrder("Văn bản A", "Văn bản B");
        assertThat(visible).isNotBlank();
    }

    @Test
    void exportBySelectedIdsSilentlyDropsDocumentsOutsideViewerScope() throws IOException {
        String ownId = documents.create(clerk, request(storageA, "Văn bản A"));
        String otherId = documents.create(admin, request(storageB, "Văn bản B"));

        ExportFile file = exportService.export(clerk, OfficeExportService.Mode.EXCEL, Queue.ALL, null, null, null, null, null, null, null, List.of(ownId, otherId));
        assertThat(readTitles(file.content())).containsExactly("Văn bản A");
    }

    @Test
    void zipExportBundlesTheExcelSheetWithEveryAttachedFile() throws IOException {
        String id = documents.create(clerk, request(storageA, "Văn bản có đính kèm"));
        attachmentService.upload(clerk, id, List.of(
                new MockMultipartFile("file", "hop-dong.pdf", "application/pdf", "%PDF-1.4 noi dung pdf".getBytes(StandardCharsets.UTF_8))));

        ExportFile file = exportService.export(clerk, OfficeExportService.Mode.ZIP, Queue.ALL, null, null, null, null, null, null, null, List.of(id));
        assertThat(file.fileName()).endsWith(".zip");

        List<String> entries = new java.util.ArrayList<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(file.content()))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.add(entry.getName());
            }
        }
        assertThat(entries).contains("danh-sach-van-ban.xlsx");
        assertThat(entries.stream().anyMatch(name -> name.endsWith("hop-dong.pdf"))).isTrue();
    }

    @Test
    void importPreviewFlagsUnknownStorageAndMissingFile() throws IOException {
        MultipartFile workbook = importWorkbook(List.of(
                new String[]{"scan1.pdf", "01/CV", "Văn bản nhập 1", "INCOMING", "Công văn", "Kho A", "", ""},
                new String[]{"scan2.pdf", "02/CV", "Văn bản nhập 2", "INCOMING", "Công văn", "Kho lạ", "", ""},
                new String[]{"missing.pdf", "03/CV", "Văn bản nhập 3", "INCOMING", "Công văn", "Kho A", "", ""}));
        List<MultipartFile> uploads = List.of(pdf("scan1.pdf"), pdf("scan2.pdf"));

        PreviewResult result = importService.preview(clerk, workbook, uploads);
        assertThat(result.validCount()).isEqualTo(1);
        assertThat(result.errorCount()).isEqualTo(2);
        assertThat(result.rows().get(1).error()).contains("Không tìm thấy kho lưu trữ");
        assertThat(result.rows().get(2).error()).contains("Không tìm thấy tệp");
    }

    @Test
    void importConfirmCreatesIssuedDocumentsWithAttachmentsAndDrafter() throws IOException {
        MultipartFile workbook = importWorkbook(List.<String[]>of(
                new String[]{"scan1.pdf", "01/CV", "Văn bản nhập 1", "INCOMING", "Công văn", "Kho A", "02/01/2026", "Sở A"}));
        List<MultipartFile> uploads = List.of(pdf("scan1.pdf"));

        ImportResult result = importService.confirm(clerk, workbook, uploads);
        assertThat(result.importedRows()).isEqualTo(1);

        List<DocumentRow> created = documents.list(clerk, Queue.ALL, null, null, null, null, null, null, null, null, null, 0, 10).content();
        assertThat(created).hasSize(1);
        assertThat(created.get(0).title()).isEqualTo("Văn bản nhập 1");
        assertThat(created.get(0).status()).isEqualTo(Status.ISSUED);
        assertThat(jdbc.queryForObject("select count(*) from ofc_document_attachments where document_id = ?",
                Integer.class, created.get(0).id())).isEqualTo(1);
        assertThat(jdbc.queryForObject("select role from ofc_document_participants where document_id = ?",
                String.class, created.get(0).id())).isEqualTo("DRAFTER");
        assertThat(jdbc.queryForObject("select imported_rows from ofc_import_batches", Integer.class)).isEqualTo(1);
    }

    @Test
    void importConfirmRejectsWhenClerkCannotManageTheTargetStorage() throws IOException {
        MultipartFile workbook = importWorkbook(List.<String[]>of(
                new String[]{"scan1.pdf", "01/CV", "Văn bản nhập 1", "INCOMING", "Công văn", "Kho B", "", ""}));
        List<MultipartFile> uploads = List.of(pdf("scan1.pdf"));

        assertThatThrownBy(() -> importService.confirm(clerk, workbook, uploads))
                .isInstanceOf(OfficeException.class).hasMessageContaining("quyền quản lý kho");
    }

    @Test
    void importRejectsNonClerkNonAdminUsers() throws IOException {
        MultipartFile workbook = importWorkbook(List.<String[]>of());
        assertThatThrownBy(() -> importService.preview(outsider, workbook, List.of()))
                .isInstanceOf(OfficeException.class).hasMessageContaining("văn thư hoặc quản trị");
    }

    private DocumentRequest request(String storageId, String title) {
        return new DocumentRequest(Kind.INCOMING, type, storageId, null, title, "01/CV", null, "Sở A", null, null,
                null, null, null, null, null, null, "Nội dung", null, null, null, false, false, false, null, List.of(), List.of(), null);
    }

    private static List<String> readTitles(byte[] content) throws IOException {
        try (org.apache.poi.ss.usermodel.Workbook workbook = create(new ByteArrayInputStream(content))) {
            Sheet sheet = workbook.getSheetAt(0);
            List<String> titles = new java.util.ArrayList<>();
            for (int index = 1; index <= sheet.getLastRowNum(); index++) {
                Row row = sheet.getRow(index);
                if (row != null) {
                    titles.add(row.getCell(1).getStringCellValue());
                }
            }
            return titles;
        }
    }

    private static MultipartFile importWorkbook(List<String[]> rows) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Nhập");
            sheet.createRow(0);
            int index = 1;
            for (String[] row : rows) {
                Row sheetRow = sheet.createRow(index++);
                for (int column = 0; column < row.length; column++) {
                    sheetRow.createCell(column).setCellValue(row[column]);
                }
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            workbook.write(output);
            return new MockMultipartFile("workbook", "nhap.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", output.toByteArray());
        }
    }

    private static MockMultipartFile pdf(String name) {
        return new MockMultipartFile("files", name, "application/pdf", ("%PDF-1.7 " + name).getBytes(StandardCharsets.UTF_8));
    }

    private User user(String name, RoleEnum role, AppPermission... permissions) {
        User user = new User();
        user.setEmail(name + "@example.test");
        user.setFullName(name);
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        User saved = users.save(user);
        for (AppPermission permission : permissions) {
            grants.save(new UserAppPermission(saved.getId(), permission, "test", LocalDateTime.now()));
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
        org.springframework.messaging.simp.SimpMessagingTemplate messaging() {
            return mock(org.springframework.messaging.simp.SimpMessagingTemplate.class);
        }
    }
}
