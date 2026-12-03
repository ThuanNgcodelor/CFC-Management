package com.cfc.system.office.service;

import com.cfc.system.office.api.OfficeException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.io.IOException;
import java.io.InputStream;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads the metadata workbook for bulk import. Columns, in order: Tên tệp, Mã số văn bản,
 * Tên văn bản, Kiểu văn bản, Loại văn bản, Kho lưu trữ, Ngày ban hành, Đơn vị gửi.
 */
final class OfficeImportWorkbookParser {

    static final int MAX_ROWS = 300;
    static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    record Row(int rowNumber, String fileName, String documentNumber, String title, String kindText,
              String typeName, String storageName, String issueDateText, String senderUnit) {
    }

    private OfficeImportWorkbookParser() {
    }

    static List<Row> parse(InputStream input) throws IOException {
        List<Row> rows = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(input)) {
            Sheet sheet = workbook.getSheetAt(0);
            int last = sheet.getLastRowNum();
            if (last > MAX_ROWS) {
                throw OfficeException.badRequest("Chỉ nhập tối đa " + MAX_ROWS + " dòng mỗi lần.");
            }
            for (int index = 1; index <= last; index++) {
                org.apache.poi.ss.usermodel.Row sheetRow = sheet.getRow(index);
                if (sheetRow == null || isBlank(sheetRow)) {
                    continue;
                }
                rows.add(new Row(index + 1, text(sheetRow, 0), text(sheetRow, 1), text(sheetRow, 2),
                        text(sheetRow, 3), text(sheetRow, 4), text(sheetRow, 5), text(sheetRow, 6),
                        text(sheetRow, 7)));
            }
        } catch (IllegalArgumentException | org.apache.poi.EncryptedDocumentException exception) {
            throw OfficeException.badRequest("File danh sách không đọc được, hãy dùng file Excel (.xlsx).");
        }
        return rows;
    }

    private static boolean isBlank(org.apache.poi.ss.usermodel.Row row) {
        for (int column = 0; column < 8; column++) {
            if (!text(row, column).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private static String text(org.apache.poi.ss.usermodel.Row row, int column) {
        Cell cell = row.getCell(column);
        if (cell == null) {
            return "";
        }
        if (cell.getCellType() == CellType.NUMERIC) {
            if (org.apache.poi.ss.usermodel.DateUtil.isCellDateFormatted(cell)) {
                return DATE_FORMAT.format(cell.getLocalDateTimeCellValue());
            }
            double value = cell.getNumericCellValue();
            return value == Math.floor(value) ? String.valueOf((long) value) : String.valueOf(value);
        }
        return cell.toString().trim();
    }
}
