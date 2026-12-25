package com.ats.interview.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.interview.application.command.RescheduleInterviewCommand;
import com.ats.interview.application.event.InterviewCancelledEvent;
import com.ats.interview.application.event.InterviewScheduledEvent;
import com.ats.interview.application.response.InterviewResponse;
import com.ats.interview.application.service.InterviewAssembler;
import com.ats.interview.application.service.InterviewClock;
import com.ats.interview.application.service.InterviewLoader;
import com.ats.interview.application.service.InterviewerCalendar;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.interview.domain.repository.InterviewSlotRepository;
import com.ats.shared.security.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Reschedule (new invitations are sent, the interviewer must be free) or cancel an interview. The job's recruiter or
 * an admin. The slot the candidate had booked is not offered again: only the recruiter knows if the interviewer is
 * still available then.
 */
@Service
public class ChangeInterviewUseCase {

    private final InterviewLoader loader;
    private final InterviewRepository interviewRepository;
    private final InterviewSlotRepository slotRepository;
    private final InterviewerCalendar interviewerCalendar;
    private final ApplicationDirectory applications;
    private final InterviewAssembler assembler;
    private final ApplicationEventPublisher events;
    private final InterviewClock clock;

    public ChangeInterviewUseCase(InterviewLoader loader, InterviewRepository interviewRepository,
                                  InterviewSlotRepository slotRepository,
                                  InterviewerCalendar interviewerCalendar, ApplicationDirectory applications,
                                  InterviewAssembler assembler, ApplicationEventPublisher events,
                                  InterviewClock clock) {
        this.loader = loader;
        this.interviewRepository = interviewRepository;
        this.slotRepository = slotRepository;
        this.interviewerCalendar = interviewerCalendar;
        this.applications = applications;
        this.assembler = assembler;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public InterviewResponse reschedule(RescheduleInterviewCommand command, CurrentUser user) {
        Interview current = loader.interview(command.interviewId());
        applications.ensureCanManage(current.getApplicationId(), user);
        interviewerCalendar.lock(List.of(current.getInterviewerEmail()));
        Interview interview = loader.lockInterview(command.interviewId());
        boolean moved = !interview.getScheduledAt().equals(command.scheduledAt());
        interview.reschedule(command.scheduledAt(), command.durationMinutes(), command.location(), user.actor(),
                clock.now());
        interviewerCalendar.ensureFree(interview);
        Interview saved = interviewRepository.save(interview);
        if (moved) {
            slotRepository.cancelByInterview(saved.getId(), user.actor(), clock.now());
        }
        events.publishEvent(new InterviewScheduledEvent(saved.getId(), saved.getApplicationId(),
                saved.getRound().name(), true));
        return assembler.toResponse(saved);
    }

    @Transactional
    public InterviewResponse cancel(Long interviewId, String reason, CurrentUser user) {
        Interview interview = loader.lockInterview(interviewId);
        applications.ensureCanManage(interview.getApplicationId(), user);
        interview.cancel(reason, user.actor(), clock.now());
        Interview saved = interviewRepository.save(interview);
        slotRepository.cancelByInterview(saved.getId(), user.actor(), clock.now());
        events.publishEvent(new InterviewCancelledEvent(saved.getId(), saved.getApplicationId(),
                saved.getRound().name(), saved.getCancelReason(), true));
        return assembler.toResponse(saved);
    }
}
