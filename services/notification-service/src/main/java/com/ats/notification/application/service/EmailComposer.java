package com.ats.notification.application.service;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.interview.application.contract.BookingEmail;
import com.ats.interview.application.contract.InterviewInfo;
import com.ats.job.application.contract.JobAlertEmail;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.matching.application.contract.JobInvitationEmail;
import com.ats.notification.domain.enums.EmailType;
import com.ats.notification.domain.valueobject.AttachmentRef;
import com.ats.offer.application.contract.OfferEmail;
import com.ats.organization.application.contract.DepartmentDirectory;
import com.ats.privacy.application.contract.PrivacyAnswerEmail;
import com.ats.privacy.application.contract.PrivacyLinkEmail;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Builds the template variables of each email from the Candidate, Job, Organization and Interview modules. */
@Component
public class EmailComposer {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale.ENGLISH)
            .withZone(ClockConfiguration.BUSINESS_ZONE);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
            .withZone(ClockConfiguration.BUSINESS_ZONE);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("MMM dd, yyyy 'at' h:mm a",
            Locale.ENGLISH).withZone(ClockConfiguration.BUSINESS_ZONE);

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final ApplicationDirectory applications;
    private final JobDirectory jobs;
    private final DepartmentDirectory departments;
    private final NotificationSettings settings;

    public EmailComposer(ApplicationDirectory applications, JobDirectory jobs, DepartmentDirectory departments,
                         NotificationSettings settings) {
        this.applications = applications;
        this.jobs = jobs;
        this.departments = departments;
        this.settings = settings;
    }

    public Optional<ApplicationInfo> application(Long applicationId) {
        return applications.findById(applicationId);
    }

    /** Variables shared by every email about an application. */
    public Map<String, String> common(ApplicationInfo application) {
        Map<String, String> vars = new HashMap<>();
        vars.put("companyName", settings.getCompanyName());
        vars.put("careerSiteUrl", settings.getCareerSiteUrl());
        vars.put("candidateName", application.candidateName());
        vars.put("applicationCode", application.code());
        Optional<JobInfo> job = jobs.findById(application.jobId());
        vars.put("jobTitle", job.map(JobInfo::title).orElse(""));
        vars.put("departmentName", job.map(JobInfo::departmentId)
                .map(id -> departments.findNames(List.of(id)).get(id)).orElse(""));
        vars.put("stageName", application.stageName());
        return vars;
    }

    public EmailRequest autoReply(ApplicationInfo application, String actor) {
        Map<String, String> vars = common(application);
        vars.put("submittedAt", DATE_TIME.format(application.appliedAt()));
        vars.put("trackUrl", settings.getCareerSiteUrl() + "/my-applications");
        return new EmailRequest(EmailType.AUTO_REPLY, application.candidateEmail(), vars, application.id(), null,
                List.of(), actor);
    }

    public EmailRequest rejection(ApplicationInfo application, String rejectedAtStage, String actor) {
        Map<String, String> vars = common(application);
        if (rejectedAtStage != null) {
            vars.put("stageName", rejectedAtStage);
        }
        return new EmailRequest(EmailType.REJECTION, application.candidateEmail(), vars, application.id(), null,
                List.of(), actor);
    }

    public EmailRequest progression(ApplicationInfo application, String message, String actor) {
        Map<String, String> vars = common(application);
        vars.put("message", message == null ? "" : message);
        return new EmailRequest(EmailType.PROGRESSION, application.candidateEmail(), vars, application.id(), null,
                List.of(), actor);
    }

    public EmailRequest interviewResult(ApplicationInfo application, InterviewInfo interview, String actor) {
        Map<String, String> vars = common(application);
        vars.put("roundName", roundName(interview.round()));
        EmailType type = "PASS".equals(interview.result()) ? EmailType.INTERVIEW_RESULT_PASS
                : EmailType.INTERVIEW_RESULT_FAIL;
        return new EmailRequest(type, application.candidateEmail(), vars, application.id(), interview.id(),
                List.of(), actor);
    }

    /** Invitations of a (re)scheduled interview: the candidate, then the interviewer or hiring manager. */
    public List<EmailRequest> invitations(ApplicationInfo application, InterviewInfo interview, boolean rescheduled,
                                          String actor) {
        Map<String, String> base = common(application);
        base.putAll(slot(interview));
        base.put("updatePrefix", rescheduled ? "Updated: " : "");
        base.put("updateNotice", rescheduled ? "The interview time or place has changed. This invitation replaces"
                + " the previous one." : "");

        Map<String, String> candidateVars = new HashMap<>(base);
        EmailRequest toCandidate = new EmailRequest(EmailType.INTERVIEW_INVITATION, application.candidateEmail(),
                candidateVars, application.id(), interview.id(), List.of(calendar(interview)), actor);

        Map<String, String> panelVars = new HashMap<>(base);
        panelVars.put("candidateEmail", application.candidateEmail());
        List<AttachmentRef> files = new ArrayList<>();
        files.add(calendar(interview));
        if (application.cvId() != null) {
            files.add(new AttachmentRef(AttachmentRef.Kind.CV, application.id()));
        }
        EmailRequest toPanel;
        if ("HIRING_MANAGER".equals(interview.round())) {
            panelVars.put("hiringManagerName", interview.interviewerName());
            panelVars.put("candidateSkills", String.join(", ", application.skills()));
            panelVars.put("portalUrl", settings.getPortalUrl() + "/applications/" + application.id());
            toPanel = new EmailRequest(EmailType.HM_INTERVIEW_INVITATION, interview.interviewerEmail(), panelVars,
                    application.id(), interview.id(), files, actor);
        } else {
            panelVars.put("interviewerName", interview.interviewerName());
            if (interview.templateId() != null) {
                files.add(new AttachmentRef(AttachmentRef.Kind.INTERVIEW_TEMPLATE, interview.templateId()));
            }
            toPanel = new EmailRequest(EmailType.INTERVIEWER_INVITATION, interview.interviewerEmail(), panelVars,
                    application.id(), interview.id(), files, actor);
        }
        return List.of(toCandidate, toPanel);
    }

    /** The interviewer always; the candidate only when the recruiter cancelled (otherwise the letter explains). */
    public List<EmailRequest> cancellations(ApplicationInfo application, InterviewInfo interview, String reason,
                                            boolean notifyCandidate, String actor) {
        Map<String, String> base = common(application);
        base.putAll(slot(interview));
        base.put("reason", reason == null ? "" : reason);
        Map<String, String> panel = new HashMap<>(base);
        panel.put("recipientName", interview.interviewerName());
        EmailRequest toPanel = new EmailRequest(EmailType.INTERVIEW_CANCELLED, interview.interviewerEmail(), panel,
                application.id(), interview.id(), List.of(calendar(interview)), actor);
        if (!notifyCandidate) {
            return List.of(toPanel);
        }
        Map<String, String> candidate = new HashMap<>(base);
        candidate.put("recipientName", application.candidateName());
        return List.of(new EmailRequest(EmailType.INTERVIEW_CANCELLED, application.candidateEmail(), candidate,
                application.id(), interview.id(), List.of(calendar(interview)), actor), toPanel);
    }

    /** The candidate, then the interviewer. {@code hoursBefore} is 24 or 2. */
    public List<EmailRequest> reminders(ApplicationInfo application, InterviewInfo interview, int hoursBefore,
                                        String actor) {
        Map<String, String> base = common(application);
        base.putAll(slot(interview));
        base.put("startsIn", hoursBefore + " hours");
        Map<String, String> candidate = new HashMap<>(base);
        candidate.put("recipientName", application.candidateName());
        Map<String, String> panel = new HashMap<>(base);
        panel.put("recipientName", interview.interviewerName());
        return List.of(new EmailRequest(EmailType.INTERVIEW_REMINDER, application.candidateEmail(), candidate,
                application.id(), interview.id(), List.of(), actor), new EmailRequest(EmailType.INTERVIEW_REMINDER,
                interview.interviewerEmail(), panel, application.id(), interview.id(), List.of(), actor));
    }

    public EmailRequest booking(BookingEmail booking, String actor) {
        Map<String, String> vars = new HashMap<>();
        vars.put("candidateName", booking.recipientName());
        vars.put("jobTitle", booking.jobTitle());
        vars.put("roundName", roundName(booking.round()));
        vars.put("bookingUrl", settings.getCareerSiteUrl() + "/interview-bookings/" + booking.linkToken());
        vars.put("expiresAt", DATE_TIME.format(booking.expiresAt()));
        return new EmailRequest(EmailType.INTERVIEW_BOOKING, booking.recipientEmail(), vars, booking.applicationId(),
                null, List.of(), actor);
    }

    public EmailRequest offer(OfferEmail offer, String actor) {
        Map<String, String> vars = terms(offer);
        vars.put("offerUrl", settings.getCareerSiteUrl() + "/offers/" + offer.linkToken());
        vars.put("expiresAt", DATE_TIME.format(offer.expiresAt()));
        return new EmailRequest(EmailType.OFFER, offer.recipientEmail(), vars, offer.applicationId(), null, List.of(),
                actor);
    }

    public EmailRequest offerApproval(OfferEmail offer, boolean reminder, String actor) {
        Map<String, String> vars = terms(offer);
        vars.put("approverName", offer.recipientName());
        vars.put("reminderPrefix", reminder ? "Reminder: " : "");
        vars.put("jobSalary", offer.jobSalaryMin() == null && offer.jobSalaryMax() == null ? "Not set"
                : money(offer.jobSalaryMin(), offer.jobCurrency()) + " to " + money(offer.jobSalaryMax(),
                offer.jobCurrency()));
        vars.put("reason", text(offer.approvalReason()));
        vars.put("internalNotes", text(offer.internalNotes()));
        vars.put("reviewUrl", settings.getPortalUrl() + "/offer-approvals/" + offer.linkToken());
        return new EmailRequest(EmailType.OFFER_APPROVAL, offer.recipientEmail(), vars, offer.applicationId(), null,
                List.of(), actor);
    }

    private static Map<String, String> terms(OfferEmail offer) {
        Map<String, String> vars = new HashMap<>();
        vars.put("candidateName", offer.candidateName());
        vars.put("jobTitle", offer.jobTitle());
        vars.put("teamName", text(offer.team()));
        vars.put("baseSalary", money(offer.baseSalary(), offer.currency()));
        vars.put("startDate", offer.startDate().format(DAY));
        vars.put("candidateNotes", text(offer.candidateNotes()));
        return vars;
    }

    /** To the candidate; {@code outcome} is ACCEPTED, DECLINED, EXPIRED or WITHDRAWN. */
    public EmailRequest offerClosed(ApplicationInfo application, String outcome, String actor) {
        Map<String, String> vars = common(application);
        vars.put("message", switch (outcome) {
            case "ACCEPTED" -> "Thank you for accepting our offer. We look forward to working with you, and your"
                    + " recruiter will contact you about the next steps.";
            case "DECLINED" -> "We have received your answer and are sorry that you will not join us this time."
                    + " Thank you for your interest, and we wish you every success.";
            case "EXPIRED" -> "Our offer has expired without an answer. If you are still interested, please contact"
                    + " your recruiter.";
            case "WITHDRAWN" -> "Our offer is no longer available. Please contact your recruiter for details.";
            default -> throw new IllegalArgumentException("Unknown offer outcome: " + outcome);
        });
        return new EmailRequest(EmailType.OFFER_CLOSED, application.candidateEmail(), vars, application.id(), null,
                List.of(), actor);
    }

    public EmailRequest jobInvitation(JobInvitationEmail invitation, String actor) {
        Map<String, String> vars = new HashMap<>();
        vars.put("candidateName", invitation.candidateName());
        vars.put("jobTitle", invitation.jobTitle());
        vars.put("jobUrl", settings.getCareerSiteUrl() + "/careers/" + invitation.jobId());
        return new EmailRequest(EmailType.JOB_INVITATION, invitation.recipientEmail(), vars, null, null, List.of(),
                actor);
    }

    public EmailRequest jobAlertConfirmation(JobAlertEmail alert, String actor) {
        return new EmailRequest(EmailType.JOB_ALERT_CONFIRMATION, alert.recipientEmail(), Map.of(
                "criteria", alert.criteria(), "confirmUrl", alertUrl(alert)), null, null, List.of(), actor);
    }

    public EmailRequest jobAlert(JobAlertEmail alert, String actor) {
        String jobList = alert.jobs().stream().map(job -> job.title()
                + (job.location() == null ? "" : " (" + job.location() + ")") + "\n" + settings.getCareerSiteUrl()
                + "/careers/" + job.id()).collect(Collectors.joining("\n\n"));
        return new EmailRequest(EmailType.JOB_ALERT, alert.recipientEmail(), Map.of("criteria", alert.criteria(),
                "jobList", jobList, "manageUrl", alertUrl(alert)), null, null, List.of(), actor);
    }

    private String alertUrl(JobAlertEmail alert) {
        return settings.getCareerSiteUrl() + "/job-alerts/" + alert.linkToken();
    }

    public EmailRequest privacyLink(PrivacyLinkEmail link, String actor) {
        return new EmailRequest(EmailType.PRIVACY_LINK, link.recipientEmail(), Map.of(
                "dataUrl", settings.getCareerSiteUrl() + "/personal-data/" + link.linkToken(),
                "expiresAt", DATE_TIME.format(link.expiresAt())), null, null, List.of(), actor);
    }

    public EmailRequest privacyAnswer(PrivacyAnswerEmail answer, String actor) {
        return new EmailRequest(EmailType.PRIVACY_ANSWER, answer.recipientEmail(), Map.of("message",
                answer.message()), null, null, List.of(), actor);
    }

    /** {@code path} is a page of the portal. */
    public EmailRequest staffNotice(String email, String name, String title, String message, String path,
                                    Long applicationId, String actor) {
        return new EmailRequest(EmailType.STAFF_NOTICE, email, Map.of("recipientName", name, "title", title,
                "message", message, "openUrl", settings.getPortalUrl() + path), applicationId, null, List.of(), actor);
    }

    public String jobTitle(Long jobId) {
        return jobs.findById(jobId).map(JobInfo::title).orElse("");
    }

    public EmailRequest profileShare(ApplicationInfo application, String managerName, String managerEmail,
                                     String rawToken, Instant expiresAt, String message, String actor) {
        Map<String, String> vars = common(application);
        String link = settings.getPortalUrl() + "/hm-actions/" + rawToken;
        vars.put("hiringManagerName", managerName);
        vars.put("candidateEmail", application.candidateEmail());
        vars.put("candidatePhone", application.candidatePhone() == null ? "" : application.candidatePhone());
        vars.put("candidateSkills", String.join(", ", application.skills()));
        vars.put("candidateExperience", String.join("\n", application.experience()));
        vars.put("approveUrl", link + "?decision=APPROVE");
        vars.put("rejectUrl", link + "?decision=REJECT");
        vars.put("expiresAt", DATE_TIME.format(expiresAt));
        vars.put("message", message == null ? "" : message);
        return new EmailRequest(EmailType.HM_PROFILE_SHARE, managerEmail, vars, application.id(), null, List.of(),
                actor);
    }

    /** UC-01.10 / UC-01.7 account emails: the link opens the Career Site page that calls the Auth API. */
    public EmailRequest accountLink(EmailType type, String email, String fullName, String rawToken,
                                    Instant expiresAt) {
        Map<String, String> vars = new HashMap<>();
        vars.put("companyName", settings.getCompanyName());
        vars.put("careerSiteUrl", settings.getCareerSiteUrl());
        vars.put("candidateName", fullName);
        String path = type == EmailType.PASSWORD_RESET ? "/reset-password?token=" : "/verify-email?token=";
        vars.put(type == EmailType.PASSWORD_RESET ? "resetUrl" : "verifyUrl", settings.getCareerSiteUrl() + path
                + rawToken);
        vars.put("expiresAt", DATE_TIME.format(expiresAt));
        return new EmailRequest(type, email, vars, null, null, List.of(), "auth");
    }

    private static AttachmentRef calendar(InterviewInfo interview) {
        return new AttachmentRef(AttachmentRef.Kind.CALENDAR, interview.id());
    }

    private static String money(BigDecimal amount, String currency) {
        return amount == null ? "?" : new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.ENGLISH))
                .format(amount) + " " + currency;
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static Map<String, String> slot(InterviewInfo interview) {
        Map<String, String> vars = new HashMap<>();
        vars.put("roundName", roundName(interview.round()));
        vars.put("interviewDate", DATE.format(interview.scheduledAt()));
        vars.put("interviewTime", TIME.format(interview.scheduledAt()) + " (GMT+7)");
        vars.put("duration", interview.durationMinutes() + " minutes");
        vars.put("location", interview.location() == null ? "To be confirmed" : interview.location());
        return vars;
    }

    public static String roundName(String round) {
        return "HIRING_MANAGER".equals(round) ? "Hiring Manager Interview (Round 3)"
                : "Technical Interview (Round 2)";
    }
}
