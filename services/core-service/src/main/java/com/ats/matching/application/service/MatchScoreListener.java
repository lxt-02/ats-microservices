package com.ats.matching.application.service;

import com.ats.candidate.application.event.ApplicationStatusChangedEvent;
import com.ats.candidate.application.event.ApplicationSubmittedEvent;
import com.ats.candidate.application.event.CandidateProfileChangedEvent;
import com.ats.candidate.application.event.CandidateTransferredEvent;
import com.ats.job.application.event.JobRequirementsChangedEvent;
import com.ats.matching.application.event.ScoresRequestedEvent;
import com.ats.matching.domain.repository.MatchScoreRepository;
import com.ats.matching.domain.repository.MatchScoreRepository.RequestScope;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/**
 * Function 26: notes in the transaction of a change that scores have to be calculated again, so that none is lost
 * when the service stops before the background run.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class MatchScoreListener {

    private static final String REJECTED = "REJECTED";

    private final MatchScoreRepository scores;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public MatchScoreListener(MatchScoreRepository scores, ApplicationEventPublisher events, Clock clock) {
        this.scores = scores;
        this.events = events;
        this.clock = clock;
    }

    @EventListener
    public void on(ApplicationSubmittedEvent event) {
        scores.add(event.applicationId(), event.jobId(), event.candidateId(), event.appliedAt());
        request(RequestScope.APPLICATION, event.applicationId());
    }

    @EventListener
    public void on(CandidateTransferredEvent event) {
        scores.add(event.targetApplicationId(), event.targetJobId(), event.candidateId(), event.transferredAt());
        request(RequestScope.APPLICATION, event.targetApplicationId());
    }

    /** A reopened application missed the changes since it was closed. */
    @EventListener
    public void on(ApplicationStatusChangedEvent event) {
        if (REJECTED.equals(event.fromStatus())) {
            request(RequestScope.APPLICATION, event.applicationId());
        }
    }

    @EventListener
    public void on(CandidateProfileChangedEvent event) {
        request(RequestScope.CANDIDATE, event.candidateId());
    }

    @EventListener
    public void on(JobRequirementsChangedEvent event) {
        request(RequestScope.JOB, event.jobId());
    }

    private void request(RequestScope scope, Long id) {
        events.publishEvent(new ScoresRequestedEvent(scores.request(scope, id, clock.instant()).id()));
    }
}
