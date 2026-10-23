package com.ats.interview.domain;

import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.enums.InterviewResult;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.InterviewStatus;
import com.ats.interview.domain.valueobject.InterviewNotes;
import com.ats.shared.exception.RuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InterviewTest {

    private static final Instant NOW = Instant.parse("2026-10-23T03:00:00Z");
    private static final Instant TOMORROW = NOW.plus(Duration.ofDays(1));

    private static Interview technical() {
        return Interview.schedule(1L, 2L, 3L, InterviewRound.TECHNICAL, TOMORROW, 60, "https://meet.google.com/x",
                "Tran Van B", "B@Example.com", 99L, 5L, "7", NOW);
    }

    private static String rule(Runnable action) {
        return assertThrows(RuleViolationException.class, action::run).getRule();
    }

    @Test
    void scheduling() {
        Interview interview = technical();
        assertEquals(InterviewStatus.SCHEDULED, interview.getStatus());
        assertEquals("b@example.com", interview.getInterviewerEmail());
        assertNull(interview.getInterviewerUserId(), "technical interviewers have no account");
        assertEquals(5L, interview.getTemplateId());

        assertEquals("INTERVIEW_R2", rule(() -> Interview.schedule(1L, 2L, 3L, InterviewRound.TECHNICAL, NOW, 60,
                null, "B", "b@example.com", null, null, "7", NOW)));
        assertEquals("INTERVIEW_R11", rule(() -> Interview.schedule(1L, 2L, 3L, InterviewRound.TECHNICAL, TOMORROW,
                60, null, "B", "not-an-email", null, null, "7", NOW)));
        assertEquals("INTERVIEW_R10", rule(() -> Interview.schedule(1L, 2L, 3L, InterviewRound.HIRING_MANAGER,
                TOMORROW, 60, null, "HM", "hm@example.com", null, null, "7", NOW)));
        assertThrows(IllegalArgumentException.class, () -> Interview.schedule(1L, 2L, 3L, InterviewRound.TECHNICAL,
                TOMORROW, 5, null, "B", "b@example.com", null, null, "7", NOW));
    }

    @Test
    void notesCompleteTheTechnicalInterviewAndCanBeReplaced() {
        Interview interview = technical();
        InterviewNotes notes = new InterviewNotes("B", LocalDate.of(2026, 10, 24), InterviewResult.FAIL,
                new BigDecimal("4"), "Weak");
        interview.recordNotes(notes, "k1", "notes.xlsx", "7", NOW);
        assertEquals(InterviewStatus.COMPLETED, interview.getStatus());
        interview.recordNotes(new InterviewNotes("B", LocalDate.of(2026, 10, 24), InterviewResult.PASS,
                new BigDecimal("7"), "Corrected"), "k2", "notes-v2.xlsx", "7", NOW);
        assertEquals(InterviewResult.PASS, interview.result());
        assertEquals("INTERVIEW_R3", rule(() -> interview.reschedule(TOMORROW, 60, null, "7", NOW)));
    }

    @Test
    void cancelledOrHmInterviewsTakeNoNotes() {
        Interview cancelled = technical();
        cancelled.cancel("Candidate unavailable", "7", NOW);
        assertEquals("INTERVIEW_R3", rule(() -> cancelled.recordNotes(null, null, null, "7", NOW)));
        assertEquals("INTERVIEW_R3", rule(() -> cancelled.cancel(null, "7", NOW)));

        Interview hm = Interview.schedule(1L, 2L, 3L, InterviewRound.HIRING_MANAGER, TOMORROW, 45, "Room 1",
                "HM", "hm@example.com", 8L, 5L, "7", NOW);
        assertNull(hm.getTemplateId());
        assertEquals("INTERVIEW_R6", rule(() -> hm.recordNotes(null, null, null, "7", NOW)));
        hm.completeWithDecision(InterviewResult.PASS, "Great", LocalDate.of(2026, 10, 25), "8", NOW);
        assertEquals(InterviewStatus.COMPLETED, hm.getStatus());
        assertEquals("Great", hm.getNotes().comments());
    }

    @Test
    void reschedule() {
        Interview interview = technical();
        Instant later = TOMORROW.plus(Duration.ofHours(2));
        interview.reschedule(later, 90, " Room 2 ", "7", NOW);
        assertEquals(later, interview.getScheduledAt());
        assertEquals(90, interview.getDurationMinutes());
        assertEquals("Room 2", interview.getLocation());
    }
}
