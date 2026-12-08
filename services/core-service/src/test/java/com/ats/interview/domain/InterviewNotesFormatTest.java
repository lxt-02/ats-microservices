package com.ats.interview.domain;

import com.ats.interview.domain.enums.InterviewResult;
import com.ats.interview.domain.service.InterviewNotesFormat;
import com.ats.interview.domain.valueobject.NotesFieldError;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InterviewNotesFormatTest {

    private static Map<String, String> valid() {
        Map<String, String> values = new HashMap<>();
        values.put(InterviewNotesFormat.INTERVIEWER_NAME, "Tran Van B");
        values.put(InterviewNotesFormat.INTERVIEW_DATE, "23/10/2026");
        values.put(InterviewNotesFormat.RESULT, "Đạt");
        values.put(InterviewNotesFormat.SCORE, "8,5");
        values.put(InterviewNotesFormat.COMMENTS, "Solid Java and SQL");
        return values;
    }

    @Test
    void labelsAreMatchedLooselyInEnglishAndVietnamese() {
        assertEquals(InterviewNotesFormat.INTERVIEWER_NAME, InterviewNotesFormat.fieldOf("Interviewer Name:").orElseThrow());
        assertEquals(InterviewNotesFormat.RESULT, InterviewNotesFormat.fieldOf("Result (Pass/Fail)").orElseThrow());
        assertEquals(InterviewNotesFormat.SCORE, InterviewNotesFormat.fieldOf("Evaluation Score (1-10):").orElseThrow());
        assertEquals(InterviewNotesFormat.COMMENTS, InterviewNotesFormat.fieldOf("Nhận xét").orElseThrow());
        assertEquals(InterviewNotesFormat.INTERVIEW_DATE, InterviewNotesFormat.fieldOf("NGÀY PHỎNG VẤN").orElseThrow());
        assertTrue(InterviewNotesFormat.fieldOf("Salary").isEmpty());
    }

    @Test
    void validNotes() {
        InterviewNotesFormat.Validation validation = InterviewNotesFormat.validate(valid(), "APP-2026-00001");
        assertTrue(validation.valid());
        assertEquals(LocalDate.of(2026, 10, 23), validation.notes().interviewDate());
        assertEquals(InterviewResult.PASS, validation.notes().result());
        assertEquals(new BigDecimal("8.5"), validation.notes().score());
    }

    @Test
    void everyProblemIsReported() {
        Map<String, String> values = valid();
        values.put(InterviewNotesFormat.SCORE, "11");
        values.put(InterviewNotesFormat.RESULT, "Maybe");
        values.put(InterviewNotesFormat.INTERVIEW_DATE, "tomorrow");
        values.put(InterviewNotesFormat.COMMENTS, " ");
        values.put(InterviewNotesFormat.APPLICATION_ID, "APP-2026-00002");
        InterviewNotesFormat.Validation validation = InterviewNotesFormat.validate(values, "APP-2026-00001");
        assertFalse(validation.valid());
        assertEquals(List.of(InterviewNotesFormat.INTERVIEW_DATE, InterviewNotesFormat.RESULT,
                        InterviewNotesFormat.SCORE, InterviewNotesFormat.COMMENTS, InterviewNotesFormat.APPLICATION_ID),
                validation.errors().stream().map(NotesFieldError::field).toList());
    }

    @Test
    void missingLabelsAreReportedFirst() {
        Map<String, String> values = valid();
        values.remove(InterviewNotesFormat.COMMENTS);
        InterviewNotesFormat.Validation validation = InterviewNotesFormat.validate(values, null);
        assertEquals(List.of(new NotesFieldError(InterviewNotesFormat.COMMENTS,
                "Field \"Comments\" is missing from the file")), validation.errors());
    }

    @Test
    void scoreRules() {
        for (String bad : List.of("0", "10.5", "7.25", "abc")) {
            Map<String, String> values = valid();
            values.put(InterviewNotesFormat.SCORE, bad);
            assertFalse(InterviewNotesFormat.validate(values, null).valid(), bad);
        }
        Map<String, String> values = valid();
        values.put(InterviewNotesFormat.SCORE, "10.0");
        assertEquals(new BigDecimal("10"), InterviewNotesFormat.validate(values, null).notes().score());
    }
}
