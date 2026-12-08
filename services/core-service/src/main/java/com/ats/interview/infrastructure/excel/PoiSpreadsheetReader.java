package com.ats.interview.infrastructure.excel;

import com.ats.interview.application.port.out.SpreadsheetReader;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.service.InterviewNotesFormat;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Reads the first sheet of an .xlsx file with Apache POI. A cell whose text is a template label (e.g.
 * "Interviewer Name:") takes its value from the next cell to the right, or — when that cell is empty or another
 * label (header-row layout) — from the cell below. Formulas are read as their cached value.
 */
@Component
public class PoiSpreadsheetReader implements SpreadsheetReader {

    private static final int MAX_ROWS = 200;
    private static final int MAX_COLUMNS = 30;

    static {
        // Zip-bomb guard for uploaded workbooks
        ZipSecureFile.setMinInflateRatio(0.01);
    }

    @Override
    public Map<String, String> readFields(byte[] xlsx) {
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            if (workbook.getNumberOfSheets() == 0) {
                throw InterviewRuleViolation.invalidSpreadsheet("The workbook has no sheet.");
            }
            return read(workbook.getSheetAt(0));
        } catch (com.ats.shared.exception.RuleViolationException ex) {
            throw ex;
        } catch (Exception ex) {
            throw InterviewRuleViolation.invalidSpreadsheet("The file is not a valid Excel (.xlsx) workbook.");
        }
    }

    private static Map<String, String> read(Sheet sheet) {
        DataFormatter formatter = new DataFormatter();
        Map<String, String> fields = new LinkedHashMap<>();
        int lastRow = Math.min(sheet.getLastRowNum(), MAX_ROWS);
        for (int r = sheet.getFirstRowNum(); r <= lastRow; r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            int lastColumn = Math.min(row.getLastCellNum(), MAX_COLUMNS);
            for (int c = Math.max(row.getFirstCellNum(), 0); c < lastColumn; c++) {
                Optional<String> field = InterviewNotesFormat.fieldOf(text(row.getCell(c), formatter));
                if (field.isEmpty() || fields.containsKey(field.get())) {
                    continue;
                }
                String right = text(row.getCell(c + 1), formatter);
                String value;
                if (right != null && InterviewNotesFormat.fieldOf(right).isEmpty()) {
                    value = right;
                } else {
                    Row below = sheet.getRow(r + 1);
                    value = below == null ? null : text(below.getCell(c), formatter);
                    if (value != null && InterviewNotesFormat.fieldOf(value).isPresent()) {
                        value = null;
                    }
                }
                fields.put(field.get(), value == null ? "" : value);
            }
        }
        return fields;
    }

    private static String text(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return null;
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType()
                : cell.getCellType();
        String value = switch (type) {
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    ? LocalDate.from(cell.getLocalDateTimeCellValue()).toString()
                    : BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            case STRING -> cell.getStringCellValue();
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case BLANK, ERROR, _NONE -> null;
            default -> formatter.formatCellValue(cell);
        };
        return value == null || value.isBlank() ? null : value.trim();
    }
}
