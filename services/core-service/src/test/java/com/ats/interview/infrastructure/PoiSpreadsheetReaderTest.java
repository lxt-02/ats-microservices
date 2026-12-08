package com.ats.interview.infrastructure;

import com.ats.interview.domain.service.InterviewNotesFormat;
import com.ats.interview.infrastructure.excel.PoiSpreadsheetReader;
import com.ats.shared.exception.RuleViolationException;
import com.ats.support.Workbooks;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PoiSpreadsheetReaderTest {

    private final PoiSpreadsheetReader reader = new PoiSpreadsheetReader();

    @Test
    void keyValueLayoutWithDateAndNumberCells() {
        Map<String, Object> rows = new LinkedHashMap<>();
        rows.put("Application ID:", "APP-2026-00001");
        rows.put("Interviewer Name:", "Tran Van B");
        rows.put("Interview Date:", LocalDate.of(2026, 10, 23));
        rows.put("Result (Pass/Fail):", "Pass");
        rows.put("Evaluation Score (1-10):", 8.5);
        rows.put("Comments:", "Good");
        Map<String, String> fields = reader.readFields(Workbooks.keyValue(rows));
        assertEquals("2026-10-23", fields.get(InterviewNotesFormat.INTERVIEW_DATE));
        assertEquals("8.5", fields.get(InterviewNotesFormat.SCORE));
        assertEquals("APP-2026-00001", fields.get(InterviewNotesFormat.APPLICATION_ID));
        assertTrue(InterviewNotesFormat.validate(fields, "APP-2026-00001").valid());
    }

    @Test
    void headerRowLayout() {
        Map<String, Object> columns = new LinkedHashMap<>();
        columns.put("Interviewer Name", "Tran Van B");
        columns.put("Interview Date", "2026-10-23");
        columns.put("Result", "Fail");
        columns.put("Score", 3);
        columns.put("Comments", "Not ready");
        Map<String, String> fields = reader.readFields(Workbooks.table(columns));
        assertEquals("Tran Van B", fields.get(InterviewNotesFormat.INTERVIEWER_NAME));
        assertEquals("3", fields.get(InterviewNotesFormat.SCORE));
        assertTrue(InterviewNotesFormat.validate(fields, null).valid());
    }

    @Test
    void emptyTemplateHasEveryLabelButNoValue() {
        Map<String, String> fields = reader.readFields(Workbooks.emptyTemplate());
        assertTrue(InterviewNotesFormat.missingFields(fields).isEmpty());
        assertEquals("", fields.get(InterviewNotesFormat.COMMENTS));
    }

    @Test
    void notAWorkbook() {
        assertEquals("INTERVIEW_R7", assertThrows(RuleViolationException.class,
                () -> reader.readFields("PK not really a zip".getBytes())).getRule());
    }
}
