package com.ats.interview.application.usecase;

import com.ats.interview.application.command.PublishSlotsCommand;
import com.ats.interview.application.command.SlotPlanCommand;
import com.ats.interview.application.response.SlotPreviewResponse;
import com.ats.interview.application.response.SlotResponse;
import com.ats.interview.application.service.InterviewClock;
import com.ats.interview.application.service.InterviewSetup;
import com.ats.interview.application.service.InterviewerCalendar;
import com.ats.interview.application.service.JobRecruiterPolicy;
import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.SlotStatus;
import com.ats.interview.domain.exception.InterviewRuleViolation;
import com.ats.interview.domain.repository.InterviewSlotRepository;
import com.ats.interview.domain.service.SlotGenerator;
import com.ats.interview.domain.valueobject.BusyPeriod;
import com.ats.interview.domain.valueobject.InterviewSlot;
import com.ats.interview.domain.valueobject.Interviewer;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import com.ats.shared.security.CurrentUser;
import com.ats.sla.application.contract.WorkingDays;
import com.ats.user.application.response.UserResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** UC-02.21 Publish Interview Slots: preview, publish, list and cancel. */
@Service
public class ManageInterviewSlotsUseCase {

    private static final int MAX_SLOTS = 500;
    private static final int MAX_LOCATION = 500;
    private static final String BUSY = "interviewer is busy";

    private final InterviewSlotRepository slotRepository;
    private final InterviewerCalendar interviewerCalendar;
    private final InterviewSetup setup;
    private final JobRecruiterPolicy policy;
    private final WorkingDays calendar;
    private final InterviewClock clock;

    public ManageInterviewSlotsUseCase(InterviewSlotRepository slotRepository,
                                       InterviewerCalendar interviewerCalendar, InterviewSetup setup,
                                       JobRecruiterPolicy policy, WorkingDays calendar,
                                       InterviewClock clock) {
        this.slotRepository = slotRepository;
        this.interviewerCalendar = interviewerCalendar;
        this.setup = setup;
        this.policy = policy;
        this.calendar = calendar;
        this.clock = clock;
    }

    /** Busy times are shown without the job or candidate behind them (BRULE-01). */
    @Transactional(readOnly = true)
    public List<SlotPreviewResponse> preview(SlotPlanCommand command, CurrentUser user) {
        policy.ensureCanManage(command.jobId(), user);
        String email = command.round() == InterviewRound.HIRING_MANAGER
                ? setup.hiringManager(null, command.jobId()).email() : command.interviewerEmail();
        if (email == null || email.isBlank()) {
            throw InterviewRuleViolation.interviewerRequired();
        }
        List<Instant> starts = command.times().startTimes(ClockConfiguration.BUSINESS_ZONE, clock.now());
        if (starts.isEmpty()) {
            return List.of();
        }
        Duration length = Duration.ofMinutes(command.times().slotMinutes());
        List<BusyPeriod> busy = interviewerCalendar.findBusy(email, starts.getFirst(),
                starts.getLast().plus(length));
        // Weekends and holidays are not ticked (UC-04.8)
        Set<LocalDate> workingDays = starts.stream()
                .map(start -> LocalDate.ofInstant(start, ClockConfiguration.BUSINESS_ZONE)).distinct()
                .filter(calendar::isWorkingDay).collect(Collectors.toSet());
        return starts.stream().map(start -> {
            Instant end = start.plus(length);
            boolean available = busy.stream().noneMatch(other -> other.overlaps(start, end));
            return new SlotPreviewResponse(start, end, available, available
                    && workingDays.contains(LocalDate.ofInstant(start, ClockConfiguration.BUSINESS_ZONE)),
                    available ? null : BUSY);
        }).toList();
    }

    /** All or nothing: when one of the times has become busy, no slot is saved. */
    @Transactional
    public List<SlotResponse> publish(PublishSlotsCommand command, CurrentUser user) {
        policy.ensureCanManage(command.jobId(), user);
        SlotGenerator.checkLength(command.slotMinutes());
        String location = command.location() == null ? "" : command.location().trim();
        if (location.isEmpty() || location.length() > MAX_LOCATION) {
            throw InterviewRuleViolation.invalidSlots("Enter a location or meeting link of at most 500 characters.");
        }
        List<Instant> starts = command.startTimes().stream().sorted().toList();
        if (starts.isEmpty() || starts.size() > MAX_SLOTS) {
            throw InterviewRuleViolation.invalidSlots("Choose between 1 and " + MAX_SLOTS + " slots.");
        }
        Instant now = clock.now();
        if (!starts.getFirst().isAfter(now)) {
            throw InterviewRuleViolation.timeInPast();
        }
        Interviewer interviewer = interviewer(command);
        Long templateId = command.round() == InterviewRound.TECHNICAL ? setup.template(command.templateId()) : null;
        List<InterviewSlot> slots = new ArrayList<>();
        for (Instant start : starts) {
            if (!slots.isEmpty() && start.isBefore(slots.getLast().endsAt())) {
                throw InterviewRuleViolation.invalidSlots("The slots must not overlap each other.");
            }
            slots.add(new InterviewSlot(null, command.jobId(), command.round(), interviewer, templateId, start,
                    start.plus(Duration.ofMinutes(command.slotMinutes())), location, SlotStatus.OPEN, null));
        }
        interviewerCalendar.lock(List.of(interviewer.email()));
        interviewerCalendar.ensureFree(slots);
        slotRepository.publish(slots, user.actor(), now);
        return list(command.jobId(), command.round(), SlotStatus.OPEN, user);
    }

    /** Slots that have not started yet. */
    @Transactional(readOnly = true)
    public List<SlotResponse> list(Long jobId, InterviewRound round, SlotStatus status, CurrentUser user) {
        policy.ensureCanManage(jobId, user);
        return slotRepository.find(jobId, round, status, clock.now()).stream().map(SlotResponse::of).toList();
    }

    @Transactional
    public void cancel(Long slotId, CurrentUser user) {
        InterviewSlot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview slot not found: " + slotId));
        policy.ensureCanManage(slot.jobId(), user);
        if (!slotRepository.cancelOpen(slotId, user.actor(), clock.now())) {
            throw InterviewRuleViolation.slotNotOpen();
        }
    }

    private Interviewer interviewer(PublishSlotsCommand command) {
        if (command.round() == InterviewRound.HIRING_MANAGER) {
            UserResponse manager = setup.hiringManager(null, command.jobId());
            return Interview.interviewer(manager.fullName(), manager.email(), manager.id());
        }
        return Interview.interviewer(command.interviewerName(), command.interviewerEmail(), null);
    }
}
