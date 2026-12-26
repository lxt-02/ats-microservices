package com.ats.notification.application.service;

import com.ats.auth.application.event.RepeatedLoginFailuresEvent;
import com.ats.candidate.application.event.ApplicationStatusChangedEvent;
import com.ats.candidate.application.event.ApplicationSubmittedEvent;
import com.ats.candidate.application.event.CandidateTransferredEvent;
import com.ats.interview.application.contract.InterviewDirectory;
import com.ats.interview.application.contract.InterviewInfo;
import com.ats.interview.application.event.InterviewBookingInvitedEvent;
import com.ats.interview.application.event.InterviewCancelledEvent;
import com.ats.interview.application.event.InterviewReminderDueEvent;
import com.ats.interview.application.event.InterviewScheduledEvent;
import com.ats.interview.application.event.InterviewSlotsUnsuitableEvent;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.job.application.event.JobAlertDueEvent;
import com.ats.job.application.event.JobAlertRequestedEvent;
import com.ats.matching.application.event.JobInvitationSentEvent;
import com.ats.notification.application.port.out.EmailContents;
import com.ats.notification.domain.valueobject.UserNotification;
import com.ats.offer.application.event.OfferApprovalCompletedEvent;
import com.ats.offer.application.event.OfferApprovalRequestedEvent;
import com.ats.offer.application.event.OfferClosedEvent;
import com.ats.offer.application.event.OfferSentEvent;
import com.ats.privacy.application.event.PrivacyLinkRequestedEvent;
import com.ats.privacy.application.event.PrivacyRequestDelayedEvent;
import com.ats.privacy.application.event.PrivacyRequestFinishedEvent;
import com.ats.shared.messaging.EventMessage;
import com.ats.shared.messaging.IntegrationEvent;
import com.ats.shared.security.Roles;
import com.ats.sla.application.event.SlaAlertRaisedEvent;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Who is told what about each event (SRS 5.3.2). Events only name records, so everything is read from core-service and
 * identity-service now; what has changed since the event in a way that makes a message wrong is left out.
 */
@Component
public class NotificationPlanner {

    private static final String ACTOR = "notification";
    private static final String SCHEDULED = "SCHEDULED";
    private static final String REJECTED = "REJECTED";
    /** Difference between the clocks of two services. */
    private static final Duration CLOCK_TOLERANCE = Duration.ofMinutes(5);

    private final EmailComposer composer;
    private final EmailContents contents;
    private final InterviewDirectory interviews;
    private final JobDirectory jobs;
    private final UserAccountContract users;
    private final NotificationSettings settings;
    private final ObjectMapper json;
    private final Clock clock;
    private final Map<String, Function<EventMessage, NotificationPlan>> plans = new HashMap<>();

    public NotificationPlanner(EmailComposer composer, EmailContents contents, InterviewDirectory interviews,
                               JobDirectory jobs, UserAccountContract users, NotificationSettings settings,
                               ObjectMapper json, Clock clock) {
        this.composer = composer;
        this.contents = contents;
        this.interviews = interviews;
        this.jobs = jobs;
        this.users = users;
        this.settings = settings;
        this.json = json;
        this.clock = clock;

        on(ApplicationSubmittedEvent.class, this::submitted);
        on(ApplicationStatusChangedEvent.class, this::statusChanged);
        on(CandidateTransferredEvent.class, this::transferred);
        on(InterviewScheduledEvent.class, this::scheduled);
        on(InterviewCancelledEvent.class, this::cancelled);
        on(InterviewReminderDueEvent.class, this::reminder);
        on(InterviewBookingInvitedEvent.class, event -> contents.booking(event.invitationId())
                .map(email -> NotificationPlan.email(composer.booking(email, ACTOR))));
        on(InterviewSlotsUnsuitableEvent.class, this::slotsUnsuitable);
        on(OfferSentEvent.class, event -> contents.offer(event.offerId())
                .map(email -> NotificationPlan.email(composer.offer(email, ACTOR))));
        on(OfferApprovalRequestedEvent.class, this::approvalRequested);
        on(OfferApprovalCompletedEvent.class, this::approvalCompleted);
        on(OfferClosedEvent.class, this::offerClosed);
        on(SlaAlertRaisedEvent.class, this::slaAlert);
        on(JobInvitationSentEvent.class, event -> contents.jobInvitation(event.invitationId())
                .map(email -> NotificationPlan.email(composer.jobInvitation(email, ACTOR))));
        on(JobAlertRequestedEvent.class, event -> contents.jobAlert(event.alertId(), List.of())
                .map(email -> NotificationPlan.email(composer.jobAlertConfirmation(email, ACTOR))));
        on(JobAlertDueEvent.class, event -> contents.jobAlert(event.alertId(), event.jobIds())
                .map(email -> NotificationPlan.email(composer.jobAlert(email, ACTOR))));
        on(PrivacyLinkRequestedEvent.class, event -> contents.privacyLink(event.linkId())
                .map(email -> NotificationPlan.email(composer.privacyLink(email, ACTOR))));
        on(PrivacyRequestFinishedEvent.class, event -> contents.privacyAnswer(event.requestId())
                .map(email -> NotificationPlan.email(composer.privacyAnswer(email, ACTOR))));
        on(PrivacyRequestDelayedEvent.class, this::privacyDelayed);
        on(RepeatedLoginFailuresEvent.class, this::loginFailures);
    }

    private interface Plan<E> {

        Optional<NotificationPlan> of(E event);
    }

    private <E extends IntegrationEvent> void on(Class<E> type, Plan<E> plan) {
        String name = IntegrationEvent.typeOf(type);
        plans.put(name, message -> plan.of(json.treeToValue(message.data(), type))
                .orElse(NotificationPlan.NOTHING));
    }

    public Set<String> types() {
        return Set.copyOf(plans.keySet());
    }

    public NotificationPlan plan(EventMessage event) {
        NotificationPlan plan = plans.get(event.type()).apply(event);
        return new NotificationPlan(plan.emails().stream().map(email -> email.forEvent(event.id())).toList(),
                plan.notifications());
    }

    /** UC-01.3. */
    private Optional<NotificationPlan> submitted(ApplicationSubmittedEvent event) {
        return event.imported() ? Optional.empty() : composer.application(event.applicationId())
                .map(application -> NotificationPlan.email(composer.autoReply(application, ACTOR)));
    }

    /** UC-01.5. */
    private Optional<NotificationPlan> statusChanged(ApplicationStatusChangedEvent event) {
        if (!REJECTED.equals(event.toStatus()) || !event.candidateInformed() || !settings.isAutoRejectionLetter()) {
            return Optional.empty();
        }
        return composer.application(event.applicationId())
                .filter(application -> REJECTED.equals(application.status()))
                .map(application -> NotificationPlan.email(composer.rejection(application, null, event.changedBy())));
    }

    /** MSG-PIPE-001, to the recruiter of the job the candidate moved to. */
    private Optional<NotificationPlan> transferred(CandidateTransferredEvent event) {
        return composer.application(event.targetApplicationId()).map(application -> {
            String message = "Candidate " + application.candidateName() + " has been transferred from "
                    + composer.jobTitle(event.sourceJobId()) + " to " + composer.jobTitle(event.targetJobId()) + " by "
                    + userName(event.transferredBy()) + ".";
            return notice(recruiter(event.targetJobId()), "CANDIDATE_TRANSFERRED", "Candidate transferred", message,
                    application.id());
        });
    }

    private Optional<NotificationPlan> scheduled(InterviewScheduledEvent event) {
        return interview(event.interviewId()).filter(interview -> SCHEDULED.equals(interview.status()))
                .flatMap(interview -> composer.application(interview.applicationId())
                        .map(application -> NotificationPlan.emails(composer.invitations(application, interview,
                                event.rescheduled(), ACTOR))));
    }

    private Optional<NotificationPlan> cancelled(InterviewCancelledEvent event) {
        return interview(event.interviewId()).flatMap(interview -> composer.application(interview.applicationId())
                .map(application -> NotificationPlan.emails(composer.cancellations(application, interview,
                        interview.cancelReason(), event.byRecruiter(), ACTOR))));
    }

    /** Not for an interview that was cancelled, has started or was moved to a later time. */
    private Optional<NotificationPlan> reminder(InterviewReminderDueEvent event) {
        Instant now = clock.instant();
        Instant latestStart = now.plus(Duration.ofHours(event.hoursBefore())).plus(CLOCK_TOLERANCE);
        return interview(event.interviewId()).filter(interview -> SCHEDULED.equals(interview.status())
                        && interview.scheduledAt().isAfter(now) && !interview.scheduledAt().isAfter(latestStart))
                .flatMap(interview -> composer.application(interview.applicationId())
                        .map(application -> NotificationPlan.emails(composer.reminders(application, interview,
                                event.hoursBefore(), ACTOR))));
    }

    /** UC-01.13, 3b. */
    private Optional<NotificationPlan> slotsUnsuitable(InterviewSlotsUnsuitableEvent event) {
        return composer.application(event.applicationId()).map(application -> notice(recruiter(application.jobId()),
                "INTERVIEW_SLOTS_UNSUITABLE", "No interview time suits the candidate",
                application.candidateName() + " (" + composer.jobTitle(application.jobId())
                        + ") cannot make any of the offered interview times. Please offer other times or arrange one"
                        + " directly.", application.id()));
    }

    /** UC-03.9: the current approver; after 2 business days a reminder, and the recruiter knows. */
    private Optional<NotificationPlan> approvalRequested(OfferApprovalRequestedEvent event) {
        return contents.offerApproval(event.offerId(), event.approvalId()).map(email -> {
            List<EmailRequest> emails = new ArrayList<>(List.of(composer.offerApproval(email, event.reminder(),
                    ACTOR)));
            if (!event.reminder()) {
                return NotificationPlan.emails(emails);
            }
            NotificationPlan informed = notice(recruiter(event.jobId()), "OFFER_APPROVAL_LATE",
                    "Offer approval is taking long", email.recipientName() + " has not decided on the offer for "
                            + email.candidateName() + " (" + email.jobTitle() + ") within 2 business days. A reminder"
                            + " was sent.", event.applicationId());
            emails.addAll(informed.emails());
            return new NotificationPlan(emails, informed.notifications());
        });
    }

    private Optional<NotificationPlan> approvalCompleted(OfferApprovalCompletedEvent event) {
        return composer.application(event.applicationId()).map(application -> {
            String offer = "The offer for " + application.candidateName() + " (" + composer.jobTitle(event.jobId())
                    + ") was ";
            return notice(recruiter(event.jobId()), "OFFER_APPROVAL_COMPLETED",
                    event.approved() ? "Offer approved" : "Offer not approved", offer + (event.approved()
                            ? "approved. You can send it to the candidate." : "rejected by an approver and is a draft"
                            + " again."), application.id());
        });
    }

    private Optional<NotificationPlan> offerClosed(OfferClosedEvent event) {
        return composer.application(event.applicationId()).map(application -> {
            List<EmailRequest> emails = new ArrayList<>();
            // a rejected candidate gets the rejection letter instead
            if (!("WITHDRAWN".equals(event.outcome()) && REJECTED.equals(application.status()))) {
                emails.add(composer.offerClosed(application, event.outcome(), ACTOR));
            }
            List<UserResponse> staff = new ArrayList<>();
            if (!"WITHDRAWN".equals(event.outcome())) {
                staff.addAll(recruiter(event.jobId()));
                if (!"EXPIRED".equals(event.outcome())) {
                    staff.addAll(user(jobs.findById(event.jobId()).map(JobInfo::hiringManagerId)));
                }
            }
            String what = switch (event.outcome()) {
                case "ACCEPTED" -> "accepted";
                case "DECLINED" -> "declined";
                default -> "did not answer in time";
            };
            NotificationPlan notice = notice(staff, "OFFER_" + event.outcome(), "Offer "
                            + event.outcome().toLowerCase(Locale.ROOT), application.candidateName() + " "
                            + what + ("EXPIRED".equals(event.outcome()) ? ": the offer for " : " the offer for ")
                            + composer.jobTitle(event.jobId()) + ("EXPIRED".equals(event.outcome()) ? " has expired."
                            : "."), application.id());
            emails.addAll(notice.emails());
            return new NotificationPlan(emails, notice.notifications());
        });
    }

    /** Function 27. The HR director is an address, not a user, and only gets the email. */
    private Optional<NotificationPlan> slaAlert(SlaAlertRaisedEvent event) {
        return contents.slaAlert(event.alertId()).map(alert -> {
            String title = switch (event.level()) {
                case "WARNING" -> "Stage time limit is near";
                case "DUE" -> "Stage time limit reached";
                default -> "Overdue application needs attention";
            };
            String path = applicationPath(event.applicationId());
            return new NotificationPlan(List.of(composer.staffNotice(alert.recipientEmail(), alert.recipientName(),
                    title, alert.message() + " (" + alert.jobTitle() + ")", path, event.applicationId(), ACTOR)),
                    event.recipientUserId() == null ? List.of() : List.of(notification(event.recipientUserId(),
                            "SLA_" + event.level(), title, alert.message() + " (" + alert.jobTitle() + ")", path,
                            event.applicationId())));
        });
    }

    private Optional<NotificationPlan> privacyDelayed(PrivacyRequestDelayedEvent event) {
        return Optional.of(notice(users.findActiveByRole(Roles.ADMIN), "PRIVACY_REQUEST_DELAYED",
                "Erasure request is delayed", "Erasure request " + event.requestId() + " is not finished after 24"
                        + " hours. Not confirmed by: " + String.join(", ", event.pendingServices()) + ".",
                "/admin/privacy", null));
    }

    /** NFR-SEC-03. */
    private Optional<NotificationPlan> loginFailures(RepeatedLoginFailuresEvent event) {
        return Optional.of(notice(users.findActiveByRole(Roles.ADMIN), "LOGIN_FAILURES", "Many failed logins",
                event.failures() + " logins from the address " + event.ipAddress() + " failed within "
                        + event.minutes() + " minutes. Somebody may be guessing passwords.", "/admin/audit-log",
                null));
    }

    private NotificationPlan notice(List<UserResponse> recipients, String type, String title, String message,
                                    Long applicationId) {
        return notice(recipients, type, title, message, applicationPath(applicationId), applicationId);
    }

    private NotificationPlan notice(List<UserResponse> recipients, String type, String title, String message,
                                    String path, Long applicationId) {
        List<UserResponse> distinct = recipients.stream().distinct().toList();
        return new NotificationPlan(distinct.stream().map(user -> composer.staffNotice(user.email(), user.fullName(),
                title, message, path, applicationId, ACTOR)).toList(), distinct.stream()
                .map(user -> notification(user.id(), type, title, message, path, applicationId)).toList());
    }

    private UserNotification notification(Long userId, String type, String title, String message, String path,
                                          Long applicationId) {
        return new UserNotification(null, userId, type, title, message, path, applicationId, clock.instant(), null);
    }

    private static String applicationPath(Long applicationId) {
        return "/applications/" + applicationId;
    }

    private Optional<InterviewInfo> interview(Long id) {
        return interviews.findById(id);
    }

    private List<UserResponse> recruiter(Long jobId) {
        return user(jobs.findById(jobId).map(JobInfo::recruiterId));
    }

    private List<UserResponse> user(Optional<Long> id) {
        return id.flatMap(users::findById)
                .filter(user -> Objects.equals(UserAccountContract.ACTIVE_STATUS, user.status())).stream().toList();
    }

    private String userName(String actor) {
        return actor != null && actor.matches("\\d{1,18}")
                ? users.findById(Long.valueOf(actor)).map(UserResponse::fullName).orElse("a recruiter") : "a recruiter";
    }
}
