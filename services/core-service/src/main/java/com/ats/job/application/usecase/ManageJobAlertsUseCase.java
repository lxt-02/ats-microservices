package com.ats.job.application.usecase;

import com.ats.job.application.contract.JobAlertEmail;
import com.ats.job.application.contract.JobAlerts;
import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.job.application.event.JobAlertDueEvent;
import com.ats.job.application.event.JobAlertRequestedEvent;
import com.ats.job.application.port.out.JobReadQuery.JobRow;
import com.ats.job.application.port.out.JobReadQuery;
import com.ats.job.application.query.CareerJobQuery;
import com.ats.job.application.query.CareerJobSort;
import com.ats.job.application.response.JobAlertResponse;
import com.ats.job.application.service.BusinessClock;
import com.ats.job.infrastructure.persistence.mapper.JobAlertMapper;
import com.ats.job.infrastructure.persistence.record.JobAlertRecord;
import com.ats.organization.application.contract.DepartmentDirectory;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.SecureTokens;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * "Get Notified When Jobs Open". Nobody can subscribe another person: alerts are only sent after the address was
 * confirmed. Every email has the same link, which shows and cancels the subscription; its token is derived from the
 * subscription and is not stored.
 */
@Service
public class ManageJobAlertsUseCase implements JobAlerts {

    private static final Logger log = LoggerFactory.getLogger(ManageJobAlertsUseCase.class);
    private static final int MAX_PER_EMAIL = 10;
    private static final int MAX_JOBS = 20;
    private static final int BATCH = 500;
    private static final Duration CONFIRMATION_PERIOD = Duration.ofHours(48);

    private final JobAlertMapper mapper;
    private final JobReadQuery publishedJobs;
    private final JobDirectory jobs;
    private final DepartmentDirectory departments;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final BusinessClock clock;
    private final String secret;

    public ManageJobAlertsUseCase(JobAlertMapper mapper, JobReadQuery publishedJobs, JobDirectory jobs,
                                  DepartmentDirectory departments, ApplicationEventPublisher events,
                                  PlatformTransactionManager transactions, BusinessClock clock,
                                  @Value("${ats.security.jwt.secret}") String secret) {
        this.mapper = mapper;
        this.publishedJobs = publishedJobs;
        this.jobs = jobs;
        this.departments = departments;
        this.events = events;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
        this.secret = secret;
    }

    /** The answer never tells whether the address is known. The same wish sends no second email. */
    @Transactional
    public void subscribe(String email, String keyword, Long departmentId, String location) {
        JobAlertRecord alert = new JobAlertRecord();
        alert.setEmail(email.trim().toLowerCase(Locale.ROOT));
        alert.setKeyword(textOrNull(keyword));
        alert.setDepartmentId(departmentId);
        alert.setLocation(textOrNull(location));
        List<JobAlertRecord> existing = mapper.findByEmail(alert.getEmail());
        if (existing.size() >= MAX_PER_EMAIL || existing.stream().anyMatch(other -> sameWish(other, alert))) {
            return;
        }
        alert.setCreatedAt(clock.now());
        alert.setCheckedAt(clock.now());
        mapper.insert(alert);
        events.publishEvent(new JobAlertRequestedEvent(alert.getId()));
    }

    @Transactional(readOnly = true)
    public JobAlertResponse view(String token) {
        return response(load(token));
    }

    @Transactional
    public JobAlertResponse confirm(String token) {
        JobAlertRecord alert = load(token);
        mapper.confirm(alert.getId(), clock.now());
        return response(mapper.findById(alert.getId()));
    }

    @Transactional
    public void cancel(String token) {
        mapper.delete(load(token).getId());
    }

    @Override
    @Transactional
    public void forget(String email) {
        mapper.deleteByEmail(email.trim().toLowerCase(Locale.ROOT));
    }

    /** Tells every subscriber about the jobs published since the last run. */
    public void sendDue() {
        mapper.deleteUnconfirmed(clock.now().minus(CONFIRMATION_PERIOD));
        long last = 0;
        List<JobAlertRecord> batch;
        do {
            batch = mapper.findConfirmed(last, BATCH);
            for (JobAlertRecord alert : batch) {
                last = alert.getId();
                try {
                    transaction.executeWithoutResult(status -> check(alert));
                } catch (RuntimeException ex) {
                    log.error("Could not check job alert {}", alert.getId(), ex);
                }
            }
        } while (batch.size() == BATCH);
    }

    private void check(JobAlertRecord alert) {
        Instant now = clock.now();
        List<Long> found = publishedJobs.searchPublished(new CareerJobQuery(alert.getKeyword(),
                        alert.getDepartmentId(), alert.getLocation(), null, CareerJobSort.MOST_RECENT, 1, MAX_JOBS),
                clock.today()).items().stream()
                .filter(job -> job.publishedAt().isAfter(alert.getCheckedAt())).map(JobRow::id).toList();
        if (!found.isEmpty() && mapper.checked(alert.getId(), alert.getCheckedAt(), now) == 1) {
            events.publishEvent(new JobAlertDueEvent(alert.getId(), found));
        }
    }

    /** For notification-service. Without jobs it is the email that asks to confirm. */
    @Transactional(readOnly = true)
    public JobAlertEmail email(Long id, List<Long> jobIds) {
        JobAlertRecord alert = mapper.findById(id);
        if (alert == null || (alert.getConfirmedAt() != null) == jobIds.isEmpty()) {
            throw notFound();
        }
        Map<Long, JobInfo> known = jobs.findByIds(jobIds);
        Map<Long, String> locations = publishedJobs.findLocations(jobIds);
        List<JobAlertEmail.Job> open = jobIds.stream().map(known::get)
                .filter(job -> job != null && job.acceptingApplications())
                .map(job -> new JobAlertEmail.Job(job.id(), job.title(), locations.get(job.id()))).toList();
        if (open.isEmpty() && !jobIds.isEmpty()) {
            throw notFound();
        }
        JobAlertResponse wish = response(alert);
        String criteria = Stream.of(wish.keyword(), wish.departmentName(), wish.location())
                .filter(Objects::nonNull).collect(Collectors.joining(", "));
        return new JobAlertEmail(alert.getEmail(), token(alert), criteria.isEmpty() ? "All jobs" : criteria, open);
    }

    private JobAlertRecord load(String token) {
        int dot = token.indexOf('.');
        if (dot > 0 && token.substring(0, dot).matches("\\d{1,18}")) {
            JobAlertRecord alert = mapper.findById(Long.valueOf(token.substring(0, dot)));
            if (alert != null && SecureTokens.constantTimeEquals(token(alert), token)) {
                return alert;
            }
        }
        throw notFound();
    }

    private String token(JobAlertRecord alert) {
        return alert.getId() + "." + SecureTokens.hmacSha256(secret, "job-alert:" + alert.getId() + ":"
                + alert.getEmail());
    }

    private JobAlertResponse response(JobAlertRecord alert) {
        return new JobAlertResponse(alert.getEmail(), alert.getKeyword(), alert.getDepartmentId() == null ? null
                : departments.findNames(List.of(alert.getDepartmentId())).get(alert.getDepartmentId()),
                alert.getLocation(), alert.getConfirmedAt() != null);
    }

    private static boolean sameWish(JobAlertRecord a, JobAlertRecord b) {
        return Objects.equals(a.getKeyword(), b.getKeyword()) && Objects.equals(a.getLocation(), b.getLocation())
                && Objects.equals(a.getDepartmentId(), b.getDepartmentId());
    }

    private static String textOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("This subscription does not exist any more.");
    }
}
