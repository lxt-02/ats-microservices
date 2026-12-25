package com.ats.interview.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.interview.application.event.InterviewScheduledEvent;
import com.ats.interview.application.event.InterviewSlotsUnsuitableEvent;
import com.ats.interview.application.response.PublicBookingResponse;
import com.ats.interview.application.service.InterviewBooking;
import com.ats.interview.application.service.InterviewClock;
import com.ats.interview.application.service.InterviewLoader;
import com.ats.interview.domain.aggregate.BookingInvitation;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.enums.SlotStatus;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.repository.BookingInvitationRepository;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.interview.domain.repository.InterviewSlotRepository;
import com.ats.interview.domain.valueobject.InterviewSlot;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.shared.exception.RuleViolationException;
import com.ats.shared.security.SecureTokens;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * UC-01.13 Self-Schedule Interview, through the link in the invitation. The slot, the interview and the move of the
 * card are saved together. A moved interview stays with the same interviewer, so it is the same calendar entry.
 */
@Service
public class BookInterviewUseCase {

    private static final String CANDIDATE = "candidate";

    private final BookingInvitationRepository invitationRepository;
    private final InterviewSlotRepository slotRepository;
    private final InterviewRepository interviewRepository;
    private final InterviewLoader loader;
    private final InterviewBooking booking;
    private final ApplicationDirectory applications;
    private final JobDirectory jobs;
    private final ApplicationEventPublisher events;
    private final InterviewClock clock;

    public BookInterviewUseCase(BookingInvitationRepository invitationRepository,
                                InterviewSlotRepository slotRepository, InterviewRepository interviewRepository,
                                InterviewLoader loader, InterviewBooking booking, ApplicationDirectory applications,
                                JobDirectory jobs, ApplicationEventPublisher events, InterviewClock clock) {
        this.invitationRepository = invitationRepository;
        this.slotRepository = slotRepository;
        this.interviewRepository = interviewRepository;
        this.loader = loader;
        this.booking = booking;
        this.applications = applications;
        this.jobs = jobs;
        this.events = events;
        this.clock = clock;
    }

    /** Opening the link changes nothing (BRULE-20). */
    @Transactional(readOnly = true)
    public PublicBookingResponse view(String token) {
        BookingInvitation invitation = find(token);
        if (invitation.isBooked()) {
            Interview interview = loader.interview(invitation.getInterviewId());
            if (!invitation.covers(interview, clock.now())) {
                throw InterviewRuleViolation.invitationUnavailable();
            }
            return toResponse(invitation, interview);
        }
        ensureCanBook(invitation);
        return toResponse(invitation, null);
    }

    /** The first call books, the second one moves the interview; if that fails, the first booking stays. */
    @Transactional
    public PublicBookingResponse choose(String token, Long slotId) {
        BookingInvitation invitation = lock(token);
        return invitation.isBooked() ? reschedule(invitation, slotId) : book(invitation, slotId);
    }

    /** "None of these times work". */
    @Transactional
    public void reportUnsuitable(String token) {
        BookingInvitation invitation = lock(token);
        if (invitation.isBooked()) {
            if (!invitation.canReschedule(loader.interview(invitation.getInterviewId()), clock.now())) {
                throw InterviewRuleViolation.rescheduleNotAllowed();
            }
        } else {
            ensureCanBook(invitation);
        }
        if (invitation.reportUnsuitable(clock.now())) {
            invitationRepository.save(invitation);
            events.publishEvent(new InterviewSlotsUnsuitableEvent(invitation.getId(), invitation.getApplicationId(),
                    invitation.getRound().name()));
        }
    }

    private PublicBookingResponse book(BookingInvitation invitation, Long slotId) {
        ApplicationInfo application = ensureCanBook(invitation);
        InterviewSlot slot = take(invitation, slotId, null);
        Interview interview = booking.book(Interview.schedule(application.id(), application.jobId(),
                application.candidateId(), invitation.getRound(), slot.startsAt(), slot.durationMinutes(),
                slot.location(), slot.interviewer().name(), slot.interviewer().email(), slot.interviewer().userId(),
                slot.templateId(), CANDIDATE, clock.now()), application, CANDIDATE);
        slotRepository.assignInterview(slot.id(), interview.getId());
        invitation.book(interview.getId(), clock.now());
        invitationRepository.save(invitation);
        return toResponse(invitation, interview);
    }

    private PublicBookingResponse reschedule(BookingInvitation invitation, Long slotId) {
        Interview interview = loader.lockInterview(invitation.getInterviewId());
        invitation.useReschedule(interview, clock.now());
        InterviewSlot slot = take(invitation, slotId, interview);
        slotRepository.releaseByInterview(interview.getId(), CANDIDATE, clock.now());
        slotRepository.assignInterview(slot.id(), interview.getId());
        interview.reschedule(slot.startsAt(), slot.durationMinutes(), slot.location(), CANDIDATE, clock.now());
        Interview saved = interviewRepository.save(interview);
        invitationRepository.save(invitation);
        events.publishEvent(new InterviewScheduledEvent(saved.getId(), saved.getApplicationId(),
                saved.getRound().name(), true));
        return toResponse(invitation, saved);
    }

    /** Refused with MSG-SLOT-001 for everybody but the first one. */
    private InterviewSlot take(BookingInvitation invitation, Long slotId, Interview current) {
        InterviewSlot slot = slotRepository.findById(slotId)
                .filter(candidate -> isOffered(candidate, invitation, current))
                .orElseThrow(InterviewRuleViolation::slotTaken);
        if (!slotRepository.book(slotId, CANDIDATE, clock.now())) {
            throw InterviewRuleViolation.slotTaken();
        }
        return slot;
    }

    private boolean isOffered(InterviewSlot slot, BookingInvitation invitation, Interview current) {
        return slot.jobId().equals(invitation.getJobId()) && slot.round() == invitation.getRound()
                && !slot.startsAt().isBefore(clock.now().plus(BookingInvitation.BOOK_AHEAD))
                && (current == null || slot.interviewer().email().equals(current.getInterviewerEmail()));
    }

    private ApplicationInfo ensureCanBook(BookingInvitation invitation) {
        ApplicationInfo application = applications.findById(invitation.getApplicationId()).orElseThrow();
        if (!invitation.canBook(clock.now())) {
            throw InterviewRuleViolation.invitationUnavailable();
        }
        try {
            booking.ensureCanBook(application, invitation.getRound());
        } catch (RuleViolationException ex) {
            // The recruiter planned it by hand, or the candidate has left the stage: no internal details
            throw InterviewRuleViolation.invitationUnavailable();
        }
        return application;
    }

    private BookingInvitation find(String token) {
        return invitationRepository.findByLink(SecureTokens.sha256Hex(token))
                .orElseThrow(InterviewRuleViolation::invitationUnavailable);
    }

    private BookingInvitation lock(String token) {
        return invitationRepository.lockById(find(token).getId()).orElseThrow();
    }

    private PublicBookingResponse toResponse(BookingInvitation invitation, Interview interview) {
        Instant now = clock.now();
        boolean canReschedule = interview != null && invitation.canReschedule(interview, now);
        List<PublicBookingResponse.Slot> slots = interview != null && !canReschedule ? List.of()
                : slotRepository.find(invitation.getJobId(), invitation.getRound(), SlotStatus.OPEN,
                        now.plus(BookingInvitation.BOOK_AHEAD)).stream()
                .filter(slot -> isOffered(slot, invitation, interview))
                .map(slot -> new PublicBookingResponse.Slot(slot.id(), slot.startsAt(), slot.endsAt())).toList();
        return new PublicBookingResponse(jobs.findById(invitation.getJobId()).map(JobInfo::title).orElse(null),
                invitation.getRound().name(), interview == null ? invitation.getExpiresAt()
                : interview.getScheduledAt(), interview == null ? null : new PublicBookingResponse.Booked(
                interview.getScheduledAt(), interview.endsAt(), interview.getLocation(),
                interview.getInterviewerName()), canReschedule, slots);
    }
}
