package com.ats.interview.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.interview.application.contract.BookingEmail;
import com.ats.interview.application.event.InterviewBookingInvitedEvent;
import com.ats.interview.application.response.BookingInvitationResponse;
import com.ats.interview.application.response.InvitationsSentResponse;
import com.ats.interview.application.service.InterviewBooking;
import com.ats.interview.application.service.InterviewClock;
import com.ats.interview.application.service.JobRecruiterPolicy;
import com.ats.interview.domain.aggregate.BookingInvitation;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.SlotStatus;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.repository.BookingInvitationRepository;
import com.ats.interview.domain.repository.InterviewSlotRepository;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.SecureTokens;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** UC-02.21, step 5: invite candidates to choose one of the open slots, and follow up the invitations. */
@Service
public class InviteToBookUseCase {

    private static final int TOKEN_BYTES = 32;

    private final BookingInvitationRepository invitationRepository;
    private final InterviewSlotRepository slotRepository;
    private final InterviewBooking booking;
    private final JobRecruiterPolicy policy;
    private final ApplicationDirectory applications;
    private final JobDirectory jobs;
    private final ApplicationEventPublisher events;
    private final InterviewClock clock;

    public InviteToBookUseCase(BookingInvitationRepository invitationRepository,
                               InterviewSlotRepository slotRepository, InterviewBooking booking,
                               JobRecruiterPolicy policy, ApplicationDirectory applications, JobDirectory jobs,
                               ApplicationEventPublisher events, InterviewClock clock) {
        this.invitationRepository = invitationRepository;
        this.slotRepository = slotRepository;
        this.booking = booking;
        this.policy = policy;
        this.applications = applications;
        this.jobs = jobs;
        this.events = events;
        this.clock = clock;
    }

    /** All or nothing. A new invitation replaces an unused one, so a candidate has one valid link per round. */
    @Transactional
    public InvitationsSentResponse invite(Long jobId, InterviewRound round, Collection<Long> applicationIds,
                                          CurrentUser user) {
        policy.ensureCanManage(jobId, user);
        Instant now = clock.now();
        List<BookingInvitation> invitations = applicationIds.stream().distinct().sorted().map(id -> {
            ApplicationInfo application = applications.ensureCanManage(id, user);
            if (!application.jobId().equals(jobId)) {
                throw new IllegalArgumentException("Every candidate must have applied for this job");
            }
            booking.ensureCanBook(application, round);
            invitationRepository.revokeUnused(id, round);
            BookingInvitation invitation = invitationRepository.save(
                    BookingInvitation.invite(id, jobId, round, user.actor(), now));
            events.publishEvent(new InterviewBookingInvitedEvent(invitation.getId(), id, round.name()));
            return invitation;
        }).toList();
        int open = slotRepository.find(jobId, round, SlotStatus.OPEN, now.plus(BookingInvitation.BOOK_AHEAD)).size();
        String warning = open >= invitations.size() ? null : "There are " + open + " open slots for "
                + invitations.size() + " candidates. Some candidates may not find a time.";
        return new InvitationsSentResponse(toResponses(invitations), open, warning);
    }

    @Transactional(readOnly = true)
    public List<BookingInvitationResponse> list(Long jobId, InterviewRound round, CurrentUser user) {
        policy.ensureCanManage(jobId, user);
        return toResponses(invitationRepository.findByJob(jobId, round));
    }

    /** For notification-service, after InterviewBookingInvited: the email with a new link. */
    @Transactional
    public BookingEmail prepareEmail(Long invitationId) {
        BookingInvitation invitation = invitationRepository.lockById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking invitation not found: " + invitationId));
        if (!invitation.canBook(clock.now())) {
            throw InterviewRuleViolation.invitationUnavailable();
        }
        ApplicationInfo application = applications.findById(invitation.getApplicationId()).orElseThrow();
        String token = SecureTokens.randomUrlSafe(TOKEN_BYTES);
        invitationRepository.saveLink(SecureTokens.sha256Hex(token), invitationId, clock.now());
        return new BookingEmail(invitationId, application.id(), application.candidateEmail(),
                application.candidateName(), token, jobs.findById(invitation.getJobId()).map(JobInfo::title)
                .orElse(null), invitation.getRound().name(), invitation.getExpiresAt());
    }

    private List<BookingInvitationResponse> toResponses(List<BookingInvitation> invitations) {
        Map<Long, ApplicationInfo> infos = applications.findByIds(invitations.stream()
                .map(BookingInvitation::getApplicationId).toList());
        return invitations.stream().map(invitation -> new BookingInvitationResponse(invitation.getId(),
                invitation.getApplicationId(), infos.get(invitation.getApplicationId()).candidateName(),
                invitation.getRound().name(), state(invitation), invitation.getExpiresAt(),
                invitation.getInterviewId(), invitation.isRescheduleUsed(), invitation.getCreatedAt())).toList();
    }

    private String state(BookingInvitation invitation) {
        if (invitation.getUnsuitableAt() != null) {
            return "UNSUITABLE";
        }
        return invitation.isBooked() ? "BOOKED" : invitation.canBook(clock.now()) ? "WAITING" : "EXPIRED";
    }
}
