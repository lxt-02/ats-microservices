package com.ats.interview.domain.aggregate;

import com.ats.interview.domain.enums.InterviewResult;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.InterviewStatus;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.valueobject.InterviewNotes;
import com.ats.interview.domain.valueobject.Interviewer;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * An interview of one application: Technical (Round 2, external interviewer reached by email only, BRULE-02) or
 * Hiring Manager (Round 3). Technical results come from the imported Interview Notes file (BRULE-03); a hiring
 * manager interview is completed by the HM's decision in the portal.
 */
public class Interview {

    public static final int MIN_DURATION = 15;
    public static final int MAX_DURATION = 480;
    private static final int MAX_TEXT = 500;
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final Long id;
    private final Long applicationId;
    private final Long jobId;
    private final Long candidateId;
    private final InterviewRound round;
    private InterviewStatus status;
    private Instant scheduledAt;
    private int durationMinutes;
    private String location;
    private final String interviewerName;
    private final String interviewerEmail;
    private final Long interviewerUserId;
    private final Long templateId;
    private InterviewNotes notes;
    private String notesFileKey;
    private String notesFileName;
    private Instant notesImportedAt;
    private String cancelReason;
    private final Instant createdAt;
    private final String createdBy;
    private Instant updatedAt;
    private String updatedBy;

    private Interview(Long id, Long applicationId, Long jobId, Long candidateId, InterviewRound round,
                      InterviewStatus status, Instant scheduledAt, int durationMinutes, String location,
                      String interviewerName, String interviewerEmail, Long interviewerUserId, Long templateId,
                      InterviewNotes notes, String notesFileKey, String notesFileName, Instant notesImportedAt,
                      String cancelReason, Instant createdAt, String createdBy, Instant updatedAt, String updatedBy) {
        this.id = id;
        this.applicationId = Objects.requireNonNull(applicationId);
        this.jobId = Objects.requireNonNull(jobId);
        this.candidateId = Objects.requireNonNull(candidateId);
        this.round = Objects.requireNonNull(round);
        this.status = Objects.requireNonNull(status);
        this.scheduledAt = Objects.requireNonNull(scheduledAt);
        this.durationMinutes = durationMinutes;
        this.location = location;
        this.interviewerName = interviewerName;
        this.interviewerEmail = interviewerEmail;
        this.interviewerUserId = interviewerUserId;
        this.templateId = templateId;
        this.notes = notes;
        this.notesFileKey = notesFileKey;
        this.notesFileName = notesFileName;
        this.notesImportedAt = notesImportedAt;
        this.cancelReason = cancelReason;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
        this.updatedAt = updatedAt;
        this.updatedBy = updatedBy;
    }

    /**
     * UC-02.11 / UC-02.15. {@code interviewerUserId} is the hiring manager for Round 3; the interviewer of Round 2
     * has no account, only a name and an email address.
     */
    public static Interview schedule(Long applicationId, Long jobId, Long candidateId, InterviewRound round,
                                     Instant scheduledAt, int durationMinutes, String location,
                                     String interviewerName, String interviewerEmail, Long interviewerUserId,
                                     Long templateId, String actor, Instant now) {
        validateSlot(scheduledAt, durationMinutes, now);
        Interviewer interviewer = interviewer(interviewerName, interviewerEmail, interviewerUserId);
        if (round == InterviewRound.HIRING_MANAGER && interviewerUserId == null) {
            throw InterviewRuleViolation.invalidHiringManager();
        }
        return new Interview(null, applicationId, jobId, candidateId, round, InterviewStatus.SCHEDULED, scheduledAt,
                durationMinutes, cleanLocation(location), interviewer.name(), interviewer.email(),
                round == InterviewRound.HIRING_MANAGER ? interviewerUserId : null,
                round == InterviewRound.TECHNICAL ? templateId : null, null, null, null, null, null, now, actor, now,
                actor);
    }

    /** INTERVIEW_R11: a name and a valid email address, which is kept in lower case. */
    public static Interviewer interviewer(String name, String email, Long userId) {
        String cleanName = clean(name);
        String cleanEmail = clean(email);
        if (cleanName == null || cleanEmail == null || cleanName.length() > 255 || cleanEmail.length() > 255
                || !EMAIL.matcher(cleanEmail).matches()) {
            throw InterviewRuleViolation.interviewerRequired();
        }
        return new Interviewer(cleanName, cleanEmail.toLowerCase(java.util.Locale.ROOT), userId);
    }

    public static Interview restore(Long id, Long applicationId, Long jobId, Long candidateId, InterviewRound round,
                                    InterviewStatus status, Instant scheduledAt, int durationMinutes, String location,
                                    String interviewerName, String interviewerEmail, Long interviewerUserId,
                                    Long templateId, InterviewNotes notes, String notesFileKey, String notesFileName,
                                    Instant notesImportedAt, String cancelReason, Instant createdAt,
                                    String createdBy, Instant updatedAt, String updatedBy) {
        return new Interview(id, applicationId, jobId, candidateId, round, status, scheduledAt, durationMinutes,
                location, interviewerName, interviewerEmail, interviewerUserId, templateId, notes, notesFileKey,
                notesFileName, notesImportedAt, cancelReason, createdAt, createdBy, updatedAt, updatedBy);
    }

    public void reschedule(Instant newTime, int newDuration, String newLocation, String actor, Instant now) {
        ensureScheduled();
        validateSlot(newTime, newDuration, now);
        scheduledAt = newTime;
        durationMinutes = newDuration;
        location = cleanLocation(newLocation);
        touch(actor, now);
    }

    public void cancel(String reason, String actor, Instant now) {
        ensureScheduled();
        status = InterviewStatus.CANCELLED;
        String cleanReason = clean(reason);
        cancelReason = cleanReason == null ? null : cleanReason.substring(0, Math.min(cleanReason.length(), MAX_TEXT));
        touch(actor, now);
    }

    /**
     * UC-02.12: the completed Interview Notes of a technical interview. Importing again replaces the earlier
     * notes (e.g. a corrected file).
     */
    public void recordNotes(InterviewNotes importedNotes, String fileKey, String fileName, String actor,
                            Instant now) {
        if (round != InterviewRound.TECHNICAL) {
            throw InterviewRuleViolation.notesOnlyForTechnicalRound();
        }
        if (status == InterviewStatus.CANCELLED) {
            throw InterviewRuleViolation.notScheduled(status.name());
        }
        notes = Objects.requireNonNull(importedNotes);
        notesFileKey = fileKey;
        notesFileName = fileName;
        notesImportedAt = now;
        status = InterviewStatus.COMPLETED;
        touch(actor, now);
    }

    /** A hiring manager interview ends with the HM's decision (approve → PASS, reject → FAIL). */
    public void completeWithDecision(InterviewResult result, String comment, java.time.LocalDate decidedOn,
                                     String actor, Instant now) {
        if (round != InterviewRound.HIRING_MANAGER || status != InterviewStatus.SCHEDULED) {
            return;
        }
        notes = new InterviewNotes(interviewerName, decidedOn, result,
                null, clean(comment));
        status = InterviewStatus.COMPLETED;
        touch(actor, now);
    }

    public Instant endsAt() {
        return scheduledAt.plus(Duration.ofMinutes(durationMinutes));
    }

    public InterviewResult result() {
        return notes == null ? null : notes.result();
    }

    private void ensureScheduled() {
        if (status != InterviewStatus.SCHEDULED) {
            throw InterviewRuleViolation.notScheduled(status.name());
        }
    }

    private static void validateSlot(Instant time, int duration, Instant now) {
        if (time == null || !time.isAfter(now)) {
            throw InterviewRuleViolation.timeInPast();
        }
        if (duration < MIN_DURATION || duration > MAX_DURATION) {
            throw new IllegalArgumentException("Duration must be between " + MIN_DURATION + " and " + MAX_DURATION
                    + " minutes");
        }
    }

    private void touch(String actor, Instant now) {
        updatedAt = now;
        updatedBy = actor;
    }

    private static String cleanLocation(String value) {
        String clean = clean(value);
        if (clean != null && clean.length() > MAX_TEXT) {
            throw new IllegalArgumentException("Location / meeting link must be at most " + MAX_TEXT + " characters");
        }
        return clean;
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public Long getId() { return id; }
    public Long getApplicationId() { return applicationId; }
    public Long getJobId() { return jobId; }
    public Long getCandidateId() { return candidateId; }
    public InterviewRound getRound() { return round; }
    public InterviewStatus getStatus() { return status; }
    public Instant getScheduledAt() { return scheduledAt; }
    public int getDurationMinutes() { return durationMinutes; }
    public String getLocation() { return location; }
    public String getInterviewerName() { return interviewerName; }
    public String getInterviewerEmail() { return interviewerEmail; }
    public Long getInterviewerUserId() { return interviewerUserId; }
    public Long getTemplateId() { return templateId; }
    public InterviewNotes getNotes() { return notes; }
    public String getNotesFileKey() { return notesFileKey; }
    public String getNotesFileName() { return notesFileName; }
    public Instant getNotesImportedAt() { return notesImportedAt; }
    public String getCancelReason() { return cancelReason; }
    public Instant getCreatedAt() { return createdAt; }
    public String getCreatedBy() { return createdBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public String getUpdatedBy() { return updatedBy; }
}
