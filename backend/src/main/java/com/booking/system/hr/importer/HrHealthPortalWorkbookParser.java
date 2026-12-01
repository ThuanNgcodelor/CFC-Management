package com.booking.system.hr.importer;

import com.booking.system.hr.api.HrApiException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.ss.util.NumberToTextConverter;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class HrHealthPortalWorkbookParser {

    public static final int MAX_FILE_BYTES = 10 * 1024 * 1024;

    private static final int MAX_HEADER_ROW_INDEX = 29;
    private static final String EMPLOYEE_CODE = "employeeCode";
    private static final String FULL_NAME = "fullName";
    private static final String DEPARTMENT = "department";
    private static final String USERNAME = "username";
    private static final String PIN = "pin";
    private static final String WEB_URL = "webUrl";
    private static final String EMAIL = "email";
    private static final Set<String> REQUIRED_COLUMNS = Set.of(
            "sequence", EMPLOYEE_CODE, FULL_NAME, DEPARTMENT, USERNAME, PIN, WEB_URL
    );
    private static final Map<String, String> HEADER_KEYS = Map.of(
            "stt", "sequence",
            "ho ten", FULL_NAME,
            "ma nhan vien", EMPLOYEE_CODE,
            "phong ban", DEPARTMENT,
            "ten dang nhap", USERNAME,
            "pin tam", PIN,
            "dia chi web", WEB_URL,
            "email", EMAIL
    );

    public List<ParsedRow> parse(byte[] bytes) {
        validateFile(bytes);
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            DataFormatter formatter = new DataFormatter(Locale.forLanguageTag("vi-VN"));
            for (Sheet sheet : workbook) {
                Header header = findHeader(sheet, evaluator, formatter);
                if (header != null) {
                    return parseRows(sheet, header, evaluator, formatter);
                }
            }
            throw HrApiException.badRequest(
                    "HEALTH_PORTAL_HEADER_INVALID",
                    "Không tìm thấy sheet có đủ các cột tài khoản Sổ sức khỏe trong 30 dòng đầu."
            );
        } catch (HrApiException exception) {
            throw exception;
        } catch (Exception exception) {
            throw HrApiException.badRequest(
                    "HEALTH_PORTAL_XLSX_INVALID",
                    "Không thể đọc file Excel tài khoản Sổ sức khỏe."
            );
        }
    }

    private static void validateFile(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw HrApiException.badRequest("HEALTH_PORTAL_FILE_EMPTY", "File tài khoản Sổ sức khỏe đang trống.");
        }
        if (bytes.length > MAX_FILE_BYTES) {
            throw HrApiException.badRequest(
                    "HEALTH_PORTAL_FILE_TOO_LARGE",
                    "File tài khoản Sổ sức khỏe không được vượt quá 10 MB."
            );
        }
    }

    private List<ParsedRow> parseRows(
            Sheet sheet,
            Header header,
            FormulaEvaluator evaluator,
            DataFormatter formatter
    ) {
        List<ParsedRow> rows = new ArrayList<>();
        for (int rowIndex = header.rowIndex() + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) {
                continue;
            }
            ParsedRow parsedRow = parseRow(row, header.columns(), evaluator, formatter);
            if (!isBlank(parsedRow)) {
                rows.add(parsedRow);
            }
        }
        if (rows.isEmpty()) {
            throw HrApiException.badRequest(
                    "HEALTH_PORTAL_NO_ROWS",
                    "Không tìm thấy dòng tài khoản Sổ sức khỏe trong file."
            );
        }
        return List.copyOf(rows);
    }

    private ParsedRow parseRow(
            Row row,
            Map<String, Integer> columns,
            FormulaEvaluator evaluator,
            DataFormatter formatter
    ) {
        String employeeCode = text(row, columns.get(EMPLOYEE_CODE), evaluator, formatter);
        if (employeeCode != null) {
            employeeCode = employeeCode.toUpperCase(Locale.ROOT);
        }
        return new ParsedRow(
                row.getRowNum() + 1,
                employeeCode,
                text(row, columns.get(FULL_NAME), evaluator, formatter),
                text(row, columns.get(DEPARTMENT), evaluator, formatter),
                text(row, columns.get(USERNAME), evaluator, formatter),
                pin(row.getCell(columns.get(PIN)), evaluator, formatter),
                text(row, columns.get(WEB_URL), evaluator, formatter),
                text(row, columns.get(EMAIL), evaluator, formatter)
        );
    }

    private Header findHeader(Sheet sheet, FormulaEvaluator evaluator, DataFormatter formatter) {
        int lastHeaderRow = Math.min(sheet.getLastRowNum(), MAX_HEADER_ROW_INDEX);
        for (int rowIndex = 0; rowIndex <= lastHeaderRow; rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null) {
                continue;
            }
            Map<String, Integer> columns = new HashMap<>();
            for (Cell cell : row) {
                String key = HEADER_KEYS.get(normalizeHeader(format(cell, evaluator, formatter)));
                if (key != null) {
                    columns.putIfAbsent(key, cell.getColumnIndex());
                }
            }
            if (columns.keySet().containsAll(REQUIRED_COLUMNS)) {
                return new Header(rowIndex, Map.copyOf(columns));
            }
        }
        return null;
    }

    private static String pin(Cell cell, FormulaEvaluator evaluator, DataFormatter formatter) {
        if (cell == null || cell.getCellType() == CellType.BLANK) {
            return null;
        }
        CellValue evaluated = evaluator.evaluate(cell);
        if (evaluated == null) {
            return null;
        }
        if (evaluated.getCellType() == CellType.NUMERIC) {
            /*
             * Excel numeric cells do not retain leading zeroes. If the source value was saved as a number,
             * the importer can only read the numeric value that remains; it cannot reconstruct lost zeroes.
             */
            return clean(NumberToTextConverter.toText(evaluated.getNumberValue()));
        }
        if (evaluated.getCellType() == CellType.STRING) {
            return clean(evaluated.getStringValue());
        }
        return clean(format(cell, evaluator, formatter));
    }

    private static String text(
            Row row,
            Integer column,
            FormulaEvaluator evaluator,
            DataFormatter formatter
    ) {
        if (column == null) {
            return null;
        }
        return clean(format(row.getCell(column), evaluator, formatter));
    }

    private static boolean isBlank(ParsedRow row) {
        return row.employeeCode() == null
                && row.fullName() == null
                && row.department() == null
                && row.username() == null
                && row.pin() == null
                && row.webUrl() == null
                && row.email() == null;
    }

    private static String format(Cell cell, FormulaEvaluator evaluator, DataFormatter formatter) {
        return cell == null ? "" : formatter.formatCellValue(cell, evaluator);
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value.replace("_x0000_", "")
                .replace('\u0000', ' ')
                .replaceAll("\\s+", " ")
                .trim();
        return cleaned.isEmpty() ? null : cleaned;
    }

    private static String normalizeHeader(String value) {
        String cleaned = clean(value);
        if (cleaned == null) {
            return "";
        }
        String normalized = Normalizer.normalize(cleaned, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT);
        return normalized.replace('đ', 'd').replaceAll("\\s+", " ").trim();
    }

    private record Header(int rowIndex, Map<String, Integer> columns) {
    }

    public record ParsedRow(
            int rowNumber,
            String employeeCode,
            String fullName,
            String department,
            String username,
            String pin,
            String webUrl,
            String email
    ) {
        @Override
        public String toString() {
            return "ParsedRow[rowNumber=" + rowNumber
                    + ", employeeCode=" + employeeCode
                    + ", pin=[REDACTED]]";
        }
    }
}
