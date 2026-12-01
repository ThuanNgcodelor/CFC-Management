package com.booking.system.hr.importer;

import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

class HrHealthPortalWorkbookParserTest {

    private static final String[] HEADERS = {
            "STT", "Họ tên", "Mã nhân viên", "Phòng ban", "Tên đăng nhập", "PIN tạm", "Địa chỉ Web"
    };

    private final HrHealthPortalWorkbookParser parser = new HrHealthPortalWorkbookParser();

    @Test
    void mapsColumnsAndFormatsNumericPinWithoutDecimalSuffix() throws Exception {
        byte[] workbook = workbookWithPin(405095D);

        var rows = parser.parse(workbook);

        assertThat(rows).singleElement().satisfies(row -> {
            assertThat(row.rowNumber()).isEqualTo(2);
            assertThat(row.employeeCode()).isEqualTo("A123");
            assertThat(row.fullName()).isEqualTo("Nguyễn Văn An");
            assertThat(row.department()).isEqualTo("Phòng Nhân sự");
            assertThat(row.username()).isEqualTo("an.nv");
            assertThat(row.pin()).isEqualTo("405095");
            assertThat(row.webUrl()).isEqualTo("https://heal.cfc.io.vn");
            assertThat(row.toString()).contains("pin=[REDACTED]").doesNotContain("405095");
        });
    }

    @Test
    void retainsLeadingZeroWhenPinIsStoredAsText() throws Exception {
        byte[] workbook = workbookWithPin("040509");

        var rows = parser.parse(workbook);

        assertThat(rows).singleElement().extracting(HrHealthPortalWorkbookParser.ParsedRow::pin)
                .isEqualTo("040509");
    }

    private static byte[] workbookWithPin(Object pin) throws Exception {
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Tài khoản");
            var header = sheet.createRow(0);
            for (int index = 0; index < HEADERS.length; index++) {
                header.createCell(index).setCellValue(HEADERS[index]);
            }
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue(1);
            row.createCell(1).setCellValue("Nguyễn Văn An");
            row.createCell(2).setCellValue("a123");
            row.createCell(3).setCellValue("Phòng Nhân sự");
            row.createCell(4).setCellValue("an.nv");
            if (pin instanceof Number number) {
                row.createCell(5).setCellValue(number.doubleValue());
            } else {
                row.createCell(5).setCellValue(pin.toString());
            }
            row.createCell(6).setCellValue("https://heal.cfc.io.vn");

            workbook.write(output);
            return output.toByteArray();
        }
    }
}
