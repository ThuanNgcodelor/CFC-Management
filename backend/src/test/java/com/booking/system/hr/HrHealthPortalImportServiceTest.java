package com.booking.system.hr;

import com.booking.system.hr.api.HrApiException;
import com.booking.system.hr.entity.HrEmployee;
import com.booking.system.hr.entity.HrEmployeeContact;
import com.booking.system.hr.entity.HrHealthPortalImportBatch;
import com.booking.system.hr.entity.HrHealthPortalImportRow;
import com.booking.system.hr.importer.HrHealthPortalWorkbookParser;
import com.booking.system.hr.importer.HrImportActor;
import com.booking.system.hr.repository.HrEmployeeContactRepository;
import com.booking.system.hr.repository.HrEmployeeRepository;
import com.booking.system.hr.repository.HrHealthPortalImportBatchRepository;
import com.booking.system.hr.repository.HrHealthPortalImportRowRepository;
import com.booking.system.hr.service.HrHealthPortalImportPersistence;
import com.booking.system.hr.service.HrHealthPortalImportService;
import com.booking.system.notification.service.EmailService;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class HrHealthPortalImportServiceTest {

    private static final String[] HEADERS = {
            "STT", "Họ tên", "Mã nhân viên", "Phòng ban", "Tên đăng nhập", "PIN tạm", "Địa chỉ Web"
    };

    private final HrHealthPortalWorkbookParser parser = new HrHealthPortalWorkbookParser();
    private final HrEmployeeRepository employeeRepository = mock(HrEmployeeRepository.class);
    private final HrEmployeeContactRepository contactRepository = mock(HrEmployeeContactRepository.class);
    private final HrHealthPortalImportBatchRepository batchRepository = mock(HrHealthPortalImportBatchRepository.class);
    private final HrHealthPortalImportRowRepository rowRepository = mock(HrHealthPortalImportRowRepository.class);
    private final HrHealthPortalImportPersistence persistence = mock(HrHealthPortalImportPersistence.class);
    private final EmailService emailService = mock(EmailService.class);
    private final HrHealthPortalImportService service = new HrHealthPortalImportService(
            parser, employeeRepository, contactRepository, batchRepository, rowRepository, persistence, emailService);

    private final HrImportActor manager = new HrImportActor("USER:1", "Người quản trị", "ADMIN");
    private final HrImportActor employee = new HrImportActor("USER:2", "Nhân viên", "EMPLOYEE");

    @Test
    void entityNeverDeclaresAPinColumn() {
        assertThatThrownBy(() -> fieldNamed(HrHealthPortalImportRow.class, "pin"))
                .isInstanceOf(NoSuchFieldException.class);
    }

    @Test
    void previewMatchesEmployeeByCodeAndPrefersWorkEmail() throws Exception {
        HrEmployee record = employee("A123", "Nguyễn Văn An");
        when(employeeRepository.findAllByEmployeeCodeIn(any())).thenReturn(List.of(record));
        when(contactRepository.findAllByEmployeeIdIn(any())).thenReturn(List.of(contact(record, "work@cfc.io.vn", null)));

        var preview = service.preview(upload(row("A123", "Nguyễn Văn An", "an.nv", 405095D)), manager);

        assertThat(preview.matchedCount()).isEqualTo(1);
        assertThat(preview.rows()).singleElement().satisfies(row -> {
            assertThat(row.resolvedEmail()).isEqualTo("work@cfc.io.vn");
            assertThat(row.pin()).isEqualTo("405095");
        });
        verifyNoInteractions(emailService, persistence, batchRepository);
    }

    @Test
    void previewFlagsEmployeeNotFoundAndMissingEmail() throws Exception {
        when(employeeRepository.findAllByEmployeeCodeIn(any())).thenReturn(List.of());

        var preview = service.preview(upload(row("B999", "Không rõ", "unknown", 111111D)), manager);

        assertThat(preview.employeeNotFoundCount()).isEqualTo(1);
        assertThat(preview.matchedCount()).isZero();
    }

    @Test
    void previewFlagsMissingEmailWhenContactHasNoAddress() throws Exception {
        HrEmployee record = employee("C001", "Chưa có email");
        when(employeeRepository.findAllByEmployeeCodeIn(any())).thenReturn(List.of(record));
        when(contactRepository.findAllByEmployeeIdIn(any())).thenReturn(List.of(contact(record, null, null)));

        var preview = service.preview(upload(row("C001", "Chưa có email", "c.c", 222222D)), manager);

        assertThat(preview.noEmailCount()).isEqualTo(1);
        assertThat(preview.matchedCount()).isZero();
    }

    @Test
    void previewFlagsDuplicateEmployeeCodeWithinSameFile() throws Exception {
        HrEmployee record = employee("D777", "Trùng mã");
        when(employeeRepository.findAllByEmployeeCodeIn(any())).thenReturn(List.of(record));
        when(contactRepository.findAllByEmployeeIdIn(any())).thenReturn(List.of(contact(record, "d@cfc.io.vn", null)));

        var preview = service.preview(
                upload(row("D777", "Trùng mã", "d.d", 1D), row("D777", "Trùng mã", "d.d", 1D)), manager);

        assertThat(preview.duplicateCount()).isEqualTo(2);
        assertThat(preview.matchedCount()).isZero();
    }

    @Test
    void confirmSendsEmailOnlyForMatchedRowsAndNeverPersistsThePin() throws Exception {
        HrEmployee record = employee("A123", "Nguyễn Văn An");
        when(employeeRepository.findAllByEmployeeCodeIn(any())).thenReturn(List.of(record));
        when(contactRepository.findAllByEmployeeIdIn(any())).thenReturn(List.of(contact(record, null, "personal@cfc.io.vn")));
        when(emailService.sendHealthPortalAccountEmail(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(true));
        when(persistence.saveConfirmed(any(), any(), any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.confirm(upload(row("A123", "Nguyễn Văn An", "an.nv", 405095D)), null, manager);

        verify(emailService).sendHealthPortalAccountEmail(
                eq("personal@cfc.io.vn"), eq("Nguyễn Văn An"), eq("an.nv"), eq("405095"), eq("https://heal.cfc.io.vn"));
        assertThat(result.batch().sentCount()).isEqualTo(1);
        assertThat(result.batch().matchedCount()).isEqualTo(1);

        ArgumentCaptor<List<HrHealthPortalImportRow>> rowsCaptor = ArgumentCaptor.forClass(List.class);
        verify(persistence).saveConfirmed(any(HrHealthPortalImportBatch.class), rowsCaptor.capture(), eq(manager));
        assertThat(rowsCaptor.getValue()).singleElement().satisfies(row -> {
            assertThat(row.getEmailStatus().name()).isEqualTo("SENT");
            assertThat(row.toString()).doesNotContain("405095");
        });
    }

    @Test
    void confirmOnlySendsEmailToSelectedRowsAndSkipsTheRest() throws Exception {
        HrEmployee first = employee("A123", "Nguyễn Văn An");
        HrEmployee second = employee("B456", "Trần Thị Bình");
        when(employeeRepository.findAllByEmployeeCodeIn(any())).thenReturn(List.of(first, second));
        when(contactRepository.findAllByEmployeeIdIn(any())).thenReturn(List.of(
                contact(first, "an@cfc.io.vn", null), contact(second, "binh@cfc.io.vn", null)));
        when(emailService.sendHealthPortalAccountEmail(anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(true));
        when(persistence.saveConfirmed(any(), any(), any()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.confirm(
                upload(row("A123", "Nguyễn Văn An", "an.nv", 1D), row("B456", "Trần Thị Bình", "binh.tt", 2D)),
                Set.of(2),
                manager);

        verify(emailService).sendHealthPortalAccountEmail(
                eq("an@cfc.io.vn"), anyString(), anyString(), anyString(), anyString());
        assertThat(result.rows()).hasSize(2);
        assertThat(result.rows().stream().filter(row -> row.rowNumber() == 2).findFirst().orElseThrow().emailStatus().name())
                .isEqualTo("SENT");
        assertThat(result.rows().stream().filter(row -> row.rowNumber() == 3).findFirst().orElseThrow().emailStatus().name())
                .isEqualTo("SKIPPED");
    }

    @Test
    void previewFlagsRowsAlreadySentInAnEarlierBatch() throws Exception {
        HrEmployee record = employee("A123", "Nguyễn Văn An");
        when(employeeRepository.findAllByEmployeeCodeIn(any())).thenReturn(List.of(record));
        when(contactRepository.findAllByEmployeeIdIn(any())).thenReturn(List.of(contact(record, "an@cfc.io.vn", null)));
        var sentAt = java.time.LocalDateTime.of(2026, 11, 20, 9, 0);
        HrHealthPortalImportRow previouslySent = new HrHealthPortalImportRow();
        previouslySent.setEmployeeCode("A123");
        previouslySent.setSentAt(sentAt);
        when(rowRepository.findByEmployeeCodeInAndEmailStatus(any(), any())).thenReturn(List.of(previouslySent));

        var preview = service.preview(upload(row("A123", "Nguyễn Văn An", "an.nv", 1D)), manager);

        assertThat(preview.rows()).singleElement()
                .satisfies(row -> assertThat(row.previouslySentAt()).isEqualTo(sentAt));
    }

    @Test
    void confirmRejectsAFileThatWasAlreadySentWithoutSendingAnyEmail() throws Exception {
        when(batchRepository.existsByFileSha256(anyString())).thenReturn(true);

        assertThatThrownBy(() -> service.confirm(upload(row("A123", "Nguyễn Văn An", "an.nv", 1D)), null, manager))
                .isInstanceOf(HrApiException.class)
                .hasMessageContaining("trước đó");

        verifyNoInteractions(emailService, employeeRepository, contactRepository, persistence);
    }

    @Test
    void onlyAdminOrManagerCanImportHealthPortalAccounts() {
        assertThatThrownBy(() -> service.preview(upload(row("A123", "Nguyễn Văn An", "an.nv", 1D)), employee))
                .isInstanceOf(HrApiException.class)
                .hasMessageContaining("ADMIN");
    }

    private static HrEmployee employee(String code, String fullName) {
        HrEmployee record = new HrEmployee();
        record.setId("emp-" + code);
        record.setEmployeeCode(code);
        record.setFullName(fullName);
        return record;
    }

    private static HrEmployeeContact contact(HrEmployee record, String workEmail, String personalEmail) {
        HrEmployeeContact contact = new HrEmployeeContact();
        contact.setEmployeeId(record.getId());
        contact.setWorkEmail(workEmail);
        contact.setPersonalEmail(personalEmail);
        return contact;
    }

    private static void fieldNamed(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        assertThat(field).isNotNull();
    }

    private static MockMultipartFile upload(Object... rows) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Tài khoản");
            var header = sheet.createRow(0);
            for (int index = 0; index < HEADERS.length; index++) {
                header.createCell(index).setCellValue(HEADERS[index]);
            }
            int rowIndex = 1;
            for (Object value : rows) {
                String[] cells = (String[]) value;
                var row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(rowIndex - 1);
                row.createCell(1).setCellValue(cells[1]);
                row.createCell(2).setCellValue(cells[0]);
                row.createCell(3).setCellValue("Phòng ban");
                row.createCell(4).setCellValue(cells[2]);
                row.createCell(5).setCellValue(Double.parseDouble(cells[3]));
                row.createCell(6).setCellValue("https://heal.cfc.io.vn");
            }
            workbook.write(output);
            return new MockMultipartFile("file", "accounts.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", output.toByteArray());
        }
    }

    private static Object row(String employeeCode, String fullName, String username, double pin) {
        return new String[] { employeeCode, fullName, username, String.valueOf(pin) };
    }
}
