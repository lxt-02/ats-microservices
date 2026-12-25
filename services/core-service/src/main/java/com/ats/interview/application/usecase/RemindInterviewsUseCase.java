package com.ats.interview.application.usecase;

import com.ats.interview.application.event.InterviewReminderDueEvent;
import com.ats.interview.application.service.InterviewClock;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.repository.InterviewRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;

/**
 * Reminds the candidate and the interviewer 24 hours and 2 hours before the start (SRS 1.5, function 25). Every
 * reminder is claimed in the database, so several instances send it once and a moved or cancelled interview gets none.
 */
@Service
public class RemindInterviewsUseCase {

    private static final Logger log = LoggerFactory.getLogger(RemindInterviewsUseCase.class);

    private final InterviewRepository interviewRepository;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final InterviewClock clock;

    public RemindInterviewsUseCase(InterviewRepository interviewRepository, ApplicationEventPublisher events,
                                   PlatformTransactionManager transactions, InterviewClock clock) {
        this.interviewRepository = interviewRepository;
        this.events = events;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    /** The later reminder first: when both are due after a downtime, only that one is sent. */
    public void execute() {
        remind(2);
        remind(24);
    }

    private void remind(int hours) {
        for (Long id : interviewRepository.findIdsToRemind(hours, clock.now())) {
            try {
                transaction.executeWithoutResult(status -> {
                    if (interviewRepository.claimReminder(id, hours, clock.now())) {
                        send(interviewRepository.findById(id).orElseThrow(), hours);
                    }
                });
            } catch (RuntimeException ex) {
                log.error("Could not send the reminder of interview {}", id, ex);
            }
        }
    }

    /** Not when the time was chosen later than that: the invitation has just been sent. */
    private void send(Interview interview, int hours) {
        if (!interviewRepository.findPlannedAt(interview.getId())
                .isAfter(interview.getScheduledAt().minus(Duration.ofHours(hours)))) {
            events.publishEvent(new InterviewReminderDueEvent(interview.getId(), interview.getApplicationId(),
                    hours));
        }
    }
}
