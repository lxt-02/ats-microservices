package com.ats.interview.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.interview.application.command.ScheduleInterviewsCommand;
import com.ats.interview.application.event.InterviewScheduledEvent;
import com.ats.interview.application.response.InterviewResponse;
import com.ats.interview.application.service.InterviewAssembler;
import com.ats.interview.application.service.InterviewClock;
import com.ats.interview.application.service.InterviewLoader;
import com.ats.interview.application.service.InterviewerCalendar;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.aggregate.InterviewTemplate;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.interview.domain.repository.InterviewTemplateRepository;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.Roles;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * UC-02.11 Schedule Technical Interview / UC-02.15 Schedule HM Interview, for one or several candidates.
 * Round 2 needs CV Passed (the card moves to Technical Interview); Round 3 needs Technical Passed (the card moves
 * to HM Interview). The interviewer must be free (BRULE-21). Invitations are sent by the Notification module after
 * commit.
 */
@Service
public class ScheduleInterviewsUseCase {

    private static final int MAX_BATCH = 50;
    private static final DateTimeFormatter NOTE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(com.ats.shared.infrastructure.time.ClockConfiguration.BUSINESS_ZONE);

    private final ApplicationDirectory applications;
    private final JobDirectory jobs;
    private final UserAccountContract users;
    private final InterviewRepository interviewRepository;
    private final InterviewTemplateRepository templateRepository;
    private final InterviewerCalendar interviewerCalendar;
    private final InterviewLoader loader;
    private final InterviewAssembler assembler;
    private final ApplicationEventPublisher events;
    private final InterviewClock clock;

    public ScheduleInterviewsUseCase(ApplicationDirectory applications, JobDirectory jobs, UserAccountContract users,
                                     InterviewRepository interviewRepository,
                                     InterviewTemplateRepository templateRepository,
                                     InterviewerCalendar interviewerCalendar, InterviewLoader loader,
                                     InterviewAssembler assembler, ApplicationEventPublisher events,
                                     InterviewClock clock) {
        this.applications = applications;
        this.jobs = jobs;
        this.users = users;
        this.interviewRepository = interviewRepository;
        this.templateRepository = templateRepository;
        this.interviewerCalendar = interviewerCalendar;
        this.loader = loader;
        this.assembler = assembler;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public List<InterviewResponse> execute(ScheduleInterviewsCommand command, CurrentUser user) {
        if (command.items() == null || command.items().isEmpty() || command.items().size() > MAX_BATCH) {
            throw new IllegalArgumentException("Choose between 1 and " + MAX_BATCH + " candidates");
        }
        Set<Long> seen = new HashSet<>();
        for (ScheduleInterviewsCommand.Item item : command.items()) {
            if (item.applicationId() == null || !seen.add(item.applicationId())) {
                throw new IllegalArgumentException("Each candidate can appear only once");
            }
        }
        Long templateId = command.round() == InterviewRound.TECHNICAL ? resolveTemplate(command.templateId()) : null;

        List<Interview> planned = new ArrayList<>();
        for (ScheduleInterviewsCommand.Item item : command.items()) {
            planned.add(plan(item, command, templateId, user));
        }
        interviewerCalendar.lock(planned.stream().map(Interview::getInterviewerEmail).toList());

        List<Interview> scheduled = new ArrayList<>();
        for (Interview plan : planned) {
            // Read after the lock: the stage or an open interview may have changed while waiting for it
            ApplicationInfo application = applications.ensureCanManage(plan.getApplicationId(), user);
            String targetStatus = checkStage(command.round(), application);
            interviewRepository.findScheduled(application.id(), command.round()).ifPresent(open -> {
                throw InterviewRuleViolation.alreadyScheduled(application.id(), open.getId());
            });
            interviewerCalendar.ensureFree(plan);
            Interview interview = interviewRepository.save(plan);
            if (targetStatus != null) {
                applications.moveTo(application.id(), targetStatus, (command.round() == InterviewRound.TECHNICAL
                        ? "Technical interview scheduled for " : "HM interview scheduled for ")
                        + NOTE_TIME.format(interview.getScheduledAt()), user.actor());
            }
            events.publishEvent(new InterviewScheduledEvent(interview.getId(), application.id(),
                    command.round().name(), false));
            scheduled.add(interview);
        }
        return assembler.toResponses(scheduled);
    }

    private Interview plan(ScheduleInterviewsCommand.Item item, ScheduleInterviewsCommand command, Long templateId,
                           CurrentUser user) {
        ApplicationInfo application = applications.ensureCanManage(item.applicationId(), user);
        checkStage(command.round(), application);
        String interviewerName = command.interviewerName();
        String interviewerEmail = command.interviewerEmail();
        Long hiringManagerId = null;
        if (command.round() == InterviewRound.HIRING_MANAGER) {
            UserResponse manager = hiringManager(command.hiringManagerId(), application.jobId());
            hiringManagerId = manager.id();
            interviewerName = manager.fullName();
            interviewerEmail = manager.email();
        }
        return Interview.schedule(application.id(), application.jobId(), application.candidateId(), command.round(),
                item.scheduledAt(), command.durationMinutes(), command.location(), interviewerName, interviewerEmail,
                hiringManagerId, templateId, user.actor(), clock.now());
    }

    /** The pipeline state to move to, or null when the card is already at the interview stage. */
    private static String checkStage(InterviewRound round, ApplicationInfo application) {
        String status = application.status();
        if (round == InterviewRound.TECHNICAL) {
            if ("CV_PASSED".equals(status)) {
                return "TECHNICAL_INTERVIEW";
            }
            if ("TECHNICAL_INTERVIEW".equals(status)) {
                return null;
            }
        } else {
            if ("TECH_PASSED".equals(status)) {
                return "HM_INTERVIEW";
            }
            if ("HM_INTERVIEW".equals(status)) {
                return null;
            }
        }
        throw InterviewRuleViolation.wrongStage(round.name(), status);
    }

    private Long resolveTemplate(Long requested) {
        if (requested != null) {
            InterviewTemplate template = loader.template(requested);
            if (!template.isActive()) {
                throw InterviewRuleViolation.noActiveTemplate();
            }
            return template.getId();
        }
        return templateRepository.findAll(true).stream().findFirst()
                .map(InterviewTemplate::getId)
                .orElseThrow(InterviewRuleViolation::noActiveTemplate);
    }

    private UserResponse hiringManager(Long requested, Long jobId) {
        Long managerId = requested;
        if (managerId == null) {
            JobInfo job = jobs.findById(jobId).orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));
            managerId = job.hiringManagerId();
        }
        if (managerId == null) {
            throw InterviewRuleViolation.invalidHiringManager();
        }
        UserResponse manager = users.findById(managerId).orElseThrow(InterviewRuleViolation::invalidHiringManager);
        if (!Roles.HIRING_MANAGER.equals(manager.role())
                || !UserAccountContract.ACTIVE_STATUS.equals(manager.status())) {
            throw InterviewRuleViolation.invalidHiringManager();
        }
        return manager;
    }
}
