package com.ats.interview.application.service;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.interview.application.event.InterviewScheduledEvent;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;

/**
 * Saves a planned interview and moves the card to the interview stage, whether the recruiter chose the time or the
 * candidate did. The caller makes sure that the interviewer is free.
 */
@Component
public class InterviewBooking {

    private static final DateTimeFormatter NOTE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ClockConfiguration.BUSINESS_ZONE);

    private final InterviewRepository interviewRepository;
    private final ApplicationDirectory applications;
    private final ApplicationEventPublisher events;

    public InterviewBooking(InterviewRepository interviewRepository, ApplicationDirectory applications,
                            ApplicationEventPublisher events) {
        this.interviewRepository = interviewRepository;
        this.applications = applications;
        this.events = events;
    }

    /** The right stage for the round, and no other open interview. */
    public void ensureCanBook(ApplicationInfo application, InterviewRound round) {
        targetStage(round, application.status());
        interviewRepository.findScheduled(application.id(), round).ifPresent(open -> {
            throw InterviewRuleViolation.alreadyScheduled(application.id(), open.getId());
        });
    }

    public Interview book(Interview plan, ApplicationInfo application, String actor) {
        ensureCanBook(application, plan.getRound());
        String target = targetStage(plan.getRound(), application.status());
        Interview interview = interviewRepository.save(plan);
        if (!target.equals(application.status())) {
            applications.moveTo(application.id(), target, (plan.getRound() == InterviewRound.TECHNICAL
                    ? "Technical interview scheduled for " : "HM interview scheduled for ")
                    + NOTE_TIME.format(interview.getScheduledAt()), actor);
        }
        events.publishEvent(new InterviewScheduledEvent(interview.getId(), application.id(),
                interview.getRound().name(), false));
        return interview;
    }

    /** The interview stage, where the card may already be (e.g. after a cancelled interview). */
    private static String targetStage(InterviewRound round, String status) {
        String before = round == InterviewRound.TECHNICAL ? "CV_PASSED" : "TECH_PASSED";
        String target = round == InterviewRound.TECHNICAL ? "TECHNICAL_INTERVIEW" : "HM_INTERVIEW";
        if (!before.equals(status) && !target.equals(status)) {
            throw InterviewRuleViolation.wrongStage(round.name(), status);
        }
        return target;
    }
}
