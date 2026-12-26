package com.ats.notification.domain.enums;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Every automated email and the variables its template may use ({{name}}). Sensitive emails carry one-time links or a
 * salary, which are left out of the stored copy. They are sent again only when an event asked for them: then the
 * content is prepared anew with a new link. Otherwise the user can ask again.
 */
public enum EmailType {

    AUTO_REPLY(false, "submittedAt", "trackUrl"),
    INTERVIEW_INVITATION(false, "roundName", "interviewDate", "interviewTime", "duration", "location",
            "updatePrefix", "updateNotice"),
    INTERVIEWER_INVITATION(false, "interviewerName", "roundName", "interviewDate", "interviewTime", "duration",
            "location", "updatePrefix", "updateNotice", "candidateEmail"),
    HM_INTERVIEW_INVITATION(false, "hiringManagerName", "interviewDate", "interviewTime", "duration", "location",
            "updatePrefix", "updateNotice", "candidateSkills", "portalUrl"),
    INTERVIEW_CANCELLED(false, "recipientName", "roundName", "interviewDate", "interviewTime", "reason"),
    INTERVIEW_RESULT_PASS(false, "roundName"),
    INTERVIEW_RESULT_FAIL(false, "roundName"),
    REJECTION(false, "stageName"),
    PROGRESSION(false, "stageName", "message"),
    HM_PROFILE_SHARE(true, "hiringManagerName", "candidateEmail", "candidatePhone", "candidateSkills",
            "candidateExperience", "approveUrl", "rejectUrl", "expiresAt", "message"),
    PASSWORD_RESET(true, "resetUrl", "expiresAt"),
    EMAIL_VERIFICATION(true, "verifyUrl", "expiresAt"),
    OFFER(true, "teamName", "baseSalary", "startDate", "candidateNotes", "offerUrl", "expiresAt"),
    OFFER_CLOSED(false, "message"),
    OFFER_APPROVAL(true, "approverName", "reminderPrefix", "teamName", "baseSalary", "jobSalary", "startDate", "reason",
            "candidateNotes", "internalNotes", "reviewUrl"),
    INTERVIEW_BOOKING(true, "roundName", "bookingUrl", "expiresAt"),
    INTERVIEW_REMINDER(false, "recipientName", "roundName", "startsIn", "interviewDate", "interviewTime", "duration",
            "location"),
    JOB_INVITATION(false, "jobUrl"),
    JOB_ALERT_CONFIRMATION(true, "criteria", "confirmUrl"),
    JOB_ALERT(true, "criteria", "jobList", "manageUrl"),
    PRIVACY_LINK(true, "dataUrl", "expiresAt"),
    PRIVACY_ANSWER(false, "message"),
    /** Every notice to staff that also appears in the portal. */
    STAFF_NOTICE(false, "recipientName", "title", "message", "openUrl");

    /** Variables every template may use. */
    public static final List<String> COMMON_VARIABLES = List.of("companyName", "candidateName", "jobTitle",
            "departmentName", "applicationCode", "careerSiteUrl");

    private final boolean sensitive;
    private final List<String> variables;

    EmailType(boolean sensitive, String... variables) {
        this.sensitive = sensitive;
        this.variables = List.of(variables);
    }

    public boolean isSensitive() {
        return sensitive;
    }

    public Set<String> allowedVariables() {
        Set<String> all = new LinkedHashSet<>(COMMON_VARIABLES);
        all.addAll(variables);
        return all;
    }
}
