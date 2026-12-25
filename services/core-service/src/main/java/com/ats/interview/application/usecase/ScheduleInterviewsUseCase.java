package com.ats.interview.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.interview.application.command.ScheduleInterviewsCommand;
import com.ats.interview.application.response.InterviewResponse;
import com.ats.interview.application.service.InterviewAssembler;
import com.ats.interview.application.service.InterviewBooking;
import com.ats.interview.application.service.InterviewClock;
import com.ats.interview.application.service.InterviewSetup;
import com.ats.interview.application.service.InterviewerCalendar;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.shared.security.CurrentUser;
import com.ats.user.application.response.UserResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    private final ApplicationDirectory applications;
    private final InterviewSetup setup;
    private final InterviewerCalendar interviewerCalendar;
    private final InterviewBooking booking;
    private final InterviewAssembler assembler;
    private final InterviewClock clock;

    public ScheduleInterviewsUseCase(ApplicationDirectory applications, InterviewSetup setup,
                                     InterviewerCalendar interviewerCalendar, InterviewBooking booking,
                                     InterviewAssembler assembler, InterviewClock clock) {
        this.applications = applications;
        this.setup = setup;
        this.interviewerCalendar = interviewerCalendar;
        this.booking = booking;
        this.assembler = assembler;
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
        Long templateId = command.round() == InterviewRound.TECHNICAL ? setup.template(command.templateId()) : null;

        List<Interview> planned = new ArrayList<>();
        for (ScheduleInterviewsCommand.Item item : command.items()) {
            planned.add(plan(item, command, templateId, user));
        }
        interviewerCalendar.lock(planned.stream().map(Interview::getInterviewerEmail).toList());

        List<Interview> scheduled = new ArrayList<>();
        for (Interview plan : planned) {
            // Read after the lock: the stage or an open interview may have changed while waiting for it
            ApplicationInfo application = applications.ensureCanManage(plan.getApplicationId(), user);
            booking.ensureCanBook(application, command.round());
            interviewerCalendar.ensureFree(plan);
            scheduled.add(booking.book(plan, application, user.actor()));
        }
        return assembler.toResponses(scheduled);
    }

    private Interview plan(ScheduleInterviewsCommand.Item item, ScheduleInterviewsCommand command, Long templateId,
                           CurrentUser user) {
        ApplicationInfo application = applications.ensureCanManage(item.applicationId(), user);
        booking.ensureCanBook(application, command.round());
        String interviewerName = command.interviewerName();
        String interviewerEmail = command.interviewerEmail();
        Long hiringManagerId = null;
        if (command.round() == InterviewRound.HIRING_MANAGER) {
            UserResponse manager = setup.hiringManager(command.hiringManagerId(), application.jobId());
            hiringManagerId = manager.id();
            interviewerName = manager.fullName();
            interviewerEmail = manager.email();
        }
        return Interview.schedule(application.id(), application.jobId(), application.candidateId(), command.round(),
                item.scheduledAt(), command.durationMinutes(), command.location(), interviewerName, interviewerEmail,
                hiringManagerId, templateId, user.actor(), clock.now());
    }
}
