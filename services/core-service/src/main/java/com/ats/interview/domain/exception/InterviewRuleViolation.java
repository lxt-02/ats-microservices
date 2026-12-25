package com.ats.interview.domain.exception;

import com.ats.interview.domain.valueobject.NotesFieldError;
import com.ats.shared.exception.RuleViolationException;
import com.ats.shared.infrastructure.time.ClockConfiguration;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Interview and Interview Notes template rules. */
public final class InterviewRuleViolation {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ClockConfiguration.BUSINESS_ZONE);

    private InterviewRuleViolation() {
    }

    /** INTERVIEW_R1: the candidate is not at the right pipeline stage for this round. */
    public static RuleViolationException wrongStage(String round, String status) {
        String needed = "TECHNICAL".equals(round)
                ? "The candidate must have passed CV screening before a Technical Interview."
                : "The candidate must have passed the Technical Interview before a Hiring Manager Interview.";
        return new RuleViolationException("INTERVIEW_R1", needed, false, Map.of("round", round, "status", status));
    }

    /** INTERVIEW_R2: the interview time must be in the future. */
    public static RuleViolationException timeInPast() {
        return new RuleViolationException("INTERVIEW_R2", "The interview must be scheduled in the future.", true);
    }

    /** INTERVIEW_R3: only scheduled interviews can be changed or cancelled. */
    public static RuleViolationException notScheduled(String status) {
        return new RuleViolationException("INTERVIEW_R3", "Only scheduled interviews can be changed.", false,
                Map.of("status", status));
    }

    /** INTERVIEW_R4: one open interview per application and round; reschedule it instead. */
    public static RuleViolationException alreadyScheduled(Long applicationId, Long interviewId) {
        return new RuleViolationException("INTERVIEW_R4",
                "This candidate already has a scheduled interview for this round. Reschedule it instead.", false,
                Map.of("applicationId", applicationId, "interviewId", interviewId));
    }

    /** INTERVIEW_R5 (BRULE-03): the completed Interview Notes file does not match the template. */
    public static RuleViolationException invalidNotes(List<NotesFieldError> errors) {
        return new RuleViolationException("INTERVIEW_R5",
                "The Interview Notes file does not match the standard template.", true,
                Map.of("errors", errors.stream().map(error -> Map.of("field", error.field(),
                        "message", error.message())).toList()));
    }

    /** INTERVIEW_R6: Interview Notes are imported for Technical Interviews only (HMs decide in the portal). */
    public static RuleViolationException notesOnlyForTechnicalRound() {
        return new RuleViolationException("INTERVIEW_R6",
                "Interview Notes can only be imported for Technical Interviews.", false);
    }

    /** INTERVIEW_R7: interview notes file / template must be an .xlsx file of at most 5 MB. */
    public static RuleViolationException invalidSpreadsheet(String reason) {
        return new RuleViolationException("INTERVIEW_R7", reason, true);
    }

    /** INTERVIEW_R8 (UC-04.6): a template must contain every required field. */
    public static RuleViolationException templateMissingFields(List<String> missing) {
        return new RuleViolationException("INTERVIEW_R8",
                "The template is missing required fields: " + String.join(", ", missing) + ".", true,
                Map.of("missingFields", missing));
    }

    /** INTERVIEW_R9: no active Interview Notes template to attach. */
    public static RuleViolationException noActiveTemplate() {
        return new RuleViolationException("INTERVIEW_R9",
                "There is no active Interview Notes template. Ask an administrator to upload one.", false);
    }

    /** INTERVIEW_R10: the HM interview needs a user who is a hiring manager. */
    public static RuleViolationException invalidHiringManager() {
        return new RuleViolationException("INTERVIEW_R10", "Choose an active hiring manager for this interview.",
                true);
    }

    /** INTERVIEW_R11: a technical interview needs the interviewer's name and email (BRULE-02: email only). */
    public static RuleViolationException interviewerRequired() {
        return new RuleViolationException("INTERVIEW_R11",
                "Enter the interviewer's name and email address.", true);
    }

    /**
     * INTERVIEW_R12 (BRULE-21, MSG-SLOT-002): the interviewer has another interview at that time. It may belong to
     * somebody else's job, so nothing about it is told (BRULE-01).
     */
    public static RuleViolationException interviewerBusy(Long applicationId, Instant time) {
        return new RuleViolationException("INTERVIEW_R12", "The interviewer is busy at " + TIME.format(time)
                + ". Please choose another time.", false,
                Map.of("applicationId", applicationId, "scheduledAt", time.toString()));
    }

    /** The same rule for a slot that is published. */
    public static RuleViolationException interviewerBusy(Instant time) {
        return new RuleViolationException("INTERVIEW_R12", "The interviewer is busy at " + TIME.format(time)
                + ". Please choose another time.", false, Map.of("scheduledAt", time.toString()));
    }

    /** SLOT_R1 (MSG-SLOT-001): somebody else was faster. */
    public static RuleViolationException slotTaken() {
        return new RuleViolationException("SLOT_R1", "This time has just been taken. Please choose another one.",
                false);
    }

    /** SLOT_R2 (SCR-SLOT-001): the slots cannot be generated or published like this. */
    public static RuleViolationException invalidSlots(String message) {
        return new RuleViolationException("SLOT_R2", message, true);
    }

    /** SLOT_R3 (BRULE-22): the invitation has expired, was replaced, or the candidate has left the stage. */
    public static RuleViolationException invitationUnavailable() {
        return new RuleViolationException("SLOT_R3",
                "This invitation is no longer valid. Please contact the recruiter.", false);
    }

    /** SLOT_R4 (MSG-SLOT-004, BRULE-22): moved once already, or less than 24 hours before the start. */
    public static RuleViolationException rescheduleNotAllowed() {
        return new RuleViolationException("SLOT_R4",
                "This interview can no longer be rescheduled online. Please contact the recruiter.", false);
    }

    /** SLOT_R5: only open slots can be cancelled; a booked one ends with its interview. */
    public static RuleViolationException slotNotOpen() {
        return new RuleViolationException("SLOT_R5", "Only open slots can be cancelled.", false);
    }

    /** INTERVIEW_R13: the pipeline already moved on with the earlier result, so it cannot be turned around. */
    public static RuleViolationException resultAlreadyUsed(String status) {
        return new RuleViolationException("INTERVIEW_R13",
                "The candidate has already moved on with the earlier result, so it can no longer change. "
                        + "If the candidate was rejected, reopen the application first.", false,
                Map.of("status", status));
    }
}
