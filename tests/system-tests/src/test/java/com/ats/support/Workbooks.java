package com.ats.support;

import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.Map;

/** Builds small .xlsx files for tests. */
public final class Workbooks {

    private Workbooks() {
    }

    /** Label in column A, value in column B; LocalDate values become real date cells, numbers numeric cells. */
    public static byte[] keyValue(Map<String, Object> rows) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Interview Notes");
            CreationHelper helper = workbook.getCreationHelper();
            CellStyle dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(helper.createDataFormat().getFormat("dd/mm/yyyy"));
            Row title = sheet.createRow(0);
            title.createCell(0).setCellValue("INTERVIEW NOTES - TECHNICAL ROUND");
            int r = 2;
            for (Map.Entry<String, Object> entry : rows.entrySet()) {
                Row row = sheet.createRow(r++);
                row.createCell(0).setCellValue(entry.getKey());
                Object value = entry.getValue();
                if (value instanceof LocalDate date) {
                    row.createCell(1).setCellValue(date);
                    row.getCell(1).setCellStyle(dateStyle);
                } else if (value instanceof Number number) {
                    row.createCell(1).setCellValue(number.doubleValue());
                } else if (value != null) {
                    row.createCell(1).setCellValue(value.toString());
                }
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Header row of labels, values in the row below. */
    public static byte[] table(Map<String, Object> columns) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Notes");
            Row header = sheet.createRow(0);
            Row values = sheet.createRow(1);
            int c = 0;
            for (Map.Entry<String, Object> entry : columns.entrySet()) {
                header.createCell(c).setCellValue(entry.getKey());
                if (entry.getValue() instanceof Number number) {
                    values.createCell(c).setCellValue(number.doubleValue());
                } else if (entry.getValue() != null) {
                    values.createCell(c).setCellValue(entry.getValue().toString());
                }
                c++;
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** The empty company template: every label, no value. */
    public static byte[] emptyTemplate() {
        java.util.LinkedHashMap<String, Object> rows = new java.util.LinkedHashMap<>();
        for (String label : new String[]{"Application ID:", "Candidate Name:", "Interviewer Name:", "Interview Date:",
                "Result (Pass/Fail):", "Evaluation Score (1-10):", "Comments:"}) {
            rows.put(label, null);
        }
        return keyValue(rows);
    }
}
