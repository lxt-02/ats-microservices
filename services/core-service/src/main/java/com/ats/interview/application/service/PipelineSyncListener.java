package com.ats.interview.application.service;

import com.ats.candidate.application.event.ApplicationStatusChangedEvent;
import com.ats.interview.application.event.InterviewCancelledEvent;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.enums.InterviewResult;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.InterviewStatus;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.interview.domain.repository.InterviewSlotRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Keeps interviews in line with the pipeline, inside the transaction that moved the card:
 * the hiring manager's decision completes the HM interview (approve → PASS, reject → FAIL), and an application
 * that is rejected or transferred has its remaining scheduled interviews cancelled and
 * its booked slots offered again.
 */
@Component
public class PipelineSyncListener {

    private static final Set<String> CLOSED = Set.of("REJECTED", "TRANSFERRED");

    private final InterviewRepository interviewRepository;
    private final InterviewSlotRepository slotRepository;
    private final ApplicationEventPublisher events;
    private final InterviewClock clock;

    public PipelineSyncListener(InterviewRepository interviewRepository, InterviewSlotRepository slotRepository,
                                ApplicationEventPublisher events, InterviewClock clock) {
        this.interviewRepository = interviewRepository;
        this.slotRepository = slotRepository;
        this.events = events;
        this.clock = clock;
    }

    @EventListener
    public void on(ApplicationStatusChangedEvent event) {
        if ("HM_INTERVIEW".equals(event.fromStatus())
                && ("OFFERED".equals(event.toStatus()) || "REJECTED".equals(event.toStatus()))) {
            interviewRepository.findScheduled(event.applicationId(), InterviewRound.HIRING_MANAGER)
                    .ifPresent(interview -> {
                        interview.completeWithDecision("OFFERED".equals(event.toStatus()) ? InterviewResult.PASS
                                : InterviewResult.FAIL, event.note(), clock.today(), event.changedBy(), clock.now());
                        interviewRepository.save(interview);
                    });
        }
        if (CLOSED.contains(event.toStatus())) {
            for (Interview interview : interviewRepository.findByApplicationId(event.applicationId())) {
                if (interview.getStatus() == InterviewStatus.SCHEDULED) {
                    String reason = "Application " + event.toStatus().toLowerCase(java.util.Locale.ROOT);
                    interview.cancel(reason, event.changedBy(), clock.now());
                    interviewRepository.save(interview);
                    slotRepository.releaseByInterview(interview.getId(), event.changedBy(), clock.now());
                    events.publishEvent(new InterviewCancelledEvent(interview.getId(), interview.getApplicationId(),
                            interview.getRound().name(), reason, false));
                }
            }
        }
    }
}
