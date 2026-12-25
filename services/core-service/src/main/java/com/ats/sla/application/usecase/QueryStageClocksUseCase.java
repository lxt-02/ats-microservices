package com.ats.sla.application.usecase;

import com.ats.candidate.application.contract.ApplicationDirectory;
import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.Roles;
import com.ats.shared.web.PageResponse;
import com.ats.sla.application.contract.SlaAlertEmail;
import com.ats.sla.application.response.OverdueApplicationResponse;
import com.ats.sla.application.response.SlaAlertResponse;
import com.ats.sla.application.service.SlaContacts;
import com.ats.sla.domain.aggregate.StageClock;
import com.ats.sla.domain.enums.AlertLevel;
import com.ats.sla.domain.repository.SlaSettingsRepository;
import com.ats.sla.domain.repository.StageClockRepository;
import com.ats.sla.domain.valueobject.SlaAlert;
import com.ats.sla.domain.valueobject.WorkingCalendar;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** UC-02.24 Monitor Overdue Applications, and the alerts of the signed-in user. */
@Service
public class QueryStageClocksUseCase {

    private static final int MAX_ALERTS = 50;
    private static final DateTimeFormatter DUE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ClockConfiguration.BUSINESS_ZONE);

    private final StageClockRepository clocks;
    private final SlaSettingsRepository settingsRepository;
    private final ApplicationDirectory applications;
    private final JobDirectory jobs;
    private final SlaContacts contacts;
    private final Clock clock;

    public QueryStageClocksUseCase(StageClockRepository clocks, SlaSettingsRepository settingsRepository,
                                   ApplicationDirectory applications, JobDirectory jobs, SlaContacts contacts,
                                   Clock clock) {
        this.clocks = clocks;
        this.settingsRepository = settingsRepository;
        this.applications = applications;
        this.jobs = jobs;
        this.contacts = contacts;
        this.clock = clock;
    }

    /** Applications of the user's jobs that are past 80% of their limit, the earliest due time first. */
    @Transactional(readOnly = true)
    public PageResponse<OverdueApplicationResponse> overdue(CurrentUser user, int page, int size) {
        Set<Long> jobIds = user.hasRole(Roles.ADMIN) ? null : jobs.findJobIdsAssignedTo(user.userId());
        if (jobIds != null && jobIds.isEmpty()) {
            return PageResponse.of(List.of(), page, size, 0);
        }
        Instant now = clock.instant();
        List<StageClock> found = clocks.findUrgent(jobIds, now, (page - 1) * size, size);
        Map<Long, ApplicationInfo> infos =
                applications.findByIds(found.stream().map(StageClock::applicationId).toList());
        Map<Long, JobInfo> jobInfos = jobs.findByIds(found.stream().map(StageClock::jobId).distinct().toList());
        Map<Long, AlertLevel> alerts = clocks.findHighestLevels(found.stream().map(StageClock::id).toList());
        Map<Long, String> names = new HashMap<>();
        WorkingCalendar calendar = settingsRepository.load().calendar();
        return PageResponse.of(found.stream().map(item -> {
            ApplicationInfo application = infos.get(item.applicationId());
            JobInfo job = jobInfos.get(item.jobId());
            Long ownerId = contacts.userId(item.stage().owner(), item.jobId());
            String ownerName = ownerId == null ? null : names.computeIfAbsent(ownerId, id ->
                    contacts.contact(item.stage().owner(), id).map(SlaContacts.Contact::name).orElse(null));
            return new OverdueApplicationResponse(application.id(), application.code(), application.candidateId(),
                    application.candidateName(), item.jobId(), job == null ? null : job.title(),
                    item.stage().name(), application.stageName(), item.stage().owner(), ownerName,
                    item.enteredAt(), item.dueAt(), !now.isBefore(item.dueAt()),
                    calendar.between(now, item.dueAt(), ClockConfiguration.BUSINESS_ZONE).toMinutes(),
                    alerts.get(item.id()));
        }).toList(), page, size, clocks.countUrgent(jobIds, now));
    }

    /** Alerts disappear when the application leaves the stage. */
    @Transactional(readOnly = true)
    public List<SlaAlertResponse> alerts(CurrentUser user) {
        return clocks.findActiveAlerts(user.userId(), MAX_ALERTS).stream().map(alert -> {
            StageClock stageClock = clocks.findById(alert.clockId()).orElseThrow();
            return new SlaAlertResponse(alert.id(), stageClock.applicationId(), alert.level(),
                    message(alert, stageClock, applications.findById(stageClock.applicationId()).orElseThrow()),
                    alert.raisedAt());
        }).toList();
    }

    /** For notification-service; empty when nobody can be told or the application has moved on. */
    @Transactional(readOnly = true)
    public Optional<SlaAlertEmail> email(Long alertId) {
        SlaAlert alert = clocks.findAlert(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("SLA alert not found: " + alertId));
        StageClock stageClock = clocks.findById(alert.clockId()).orElseThrow();
        if (stageClock.stoppedAt() != null) {
            return Optional.empty();
        }
        ApplicationInfo application = applications.findById(stageClock.applicationId()).orElseThrow();
        return contacts.contact(alert.recipientRole(), alert.recipientUserId()).map(contact ->
                new SlaAlertEmail(alert.id(), application.id(), contact.email(), contact.name(),
                        jobs.findById(stageClock.jobId()).map(JobInfo::title).orElse(null), alert.level().name(),
                        message(alert, stageClock, application)));
    }

    /** MSG-SLA-001. The duration is in business hours, like the limit. */
    private String message(SlaAlert alert, StageClock stageClock, ApplicationInfo application) {
        Duration spent = settingsRepository.load().calendar().between(stageClock.startsAt(), alert.raisedAt(),
                ClockConfiguration.BUSINESS_ZONE);
        return "%s has been in %s for %d business hours. Due: %s.".formatted(application.candidateName(),
                application.stageName(), spent.toHours(), DUE_FORMAT.format(stageClock.dueAt()));
    }
}
