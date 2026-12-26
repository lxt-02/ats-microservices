package com.ats.reporting.application.usecase;

import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.reporting.application.query.ReportFilter;
import com.ats.reporting.application.response.RecruitmentCostResponse;
import com.ats.reporting.domain.service.RecruitmentMetrics;
import com.ats.reporting.infrastructure.persistence.RecruitmentCostMapper;
import com.ats.reporting.infrastructure.persistence.RecruitmentCostRecord;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.Roles;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * What recruiting has cost (non-UI function 18: Cost-Per-Hire). Admins enter every cost, recruiters those of their own
 * jobs (BRULE-01).
 */
@Service
public class RecruitmentCostUseCase {

    private final RecruitmentCostMapper mapper;
    private final JobDirectory jobs;
    private final Clock clock;

    public RecruitmentCostUseCase(RecruitmentCostMapper mapper, JobDirectory jobs, Clock clock) {
        this.mapper = mapper;
        this.jobs = jobs;
        this.clock = clock;
    }

    public record Cost(LocalDate date, BigDecimal amount, String source, Long jobId, String description) {
    }

    @Transactional(readOnly = true)
    public List<RecruitmentCostResponse> list(LocalDate from, LocalDate to, CurrentUser user) {
        Set<Long> scope = user.hasRole(Roles.ADMIN) ? null : jobs.findJobIdsAssignedTo(user.userId());
        List<RecruitmentCostRecord> costs = find(new ReportFilter(scope, null, null, from, to, null, null));
        Map<Long, JobInfo> titles = jobs.findByIds(costs.stream().map(RecruitmentCostRecord::getJobId)
                .filter(Objects::nonNull).distinct().toList());
        return costs.stream().map(cost -> response(cost, titles.get(cost.getJobId()))).toList();
    }

    @Transactional
    public RecruitmentCostResponse create(Cost cost, CurrentUser user) {
        RecruitmentCostRecord record = new RecruitmentCostRecord();
        record.setCreatedAt(clock.instant());
        record.setCreatedBy(user.actor());
        JobInfo job = fill(record, cost, user);
        mapper.insert(record);
        return response(record, job);
    }

    @Transactional
    public RecruitmentCostResponse update(Long id, Cost cost, CurrentUser user) {
        RecruitmentCostRecord record = load(id, user);
        JobInfo job = fill(record, cost, user);
        mapper.update(record);
        return response(record, job);
    }

    @Transactional
    public void delete(Long id, CurrentUser user) {
        load(id, user);
        mapper.delete(id);
    }

    /** The costs that belong to a report. With a department only costs of its jobs count. */
    List<RecruitmentCostRecord> find(ReportFilter filter) {
        if (filter.jobIds() != null && filter.jobIds().isEmpty()) {
            return List.of();
        }
        List<RecruitmentCostRecord> costs = mapper.find(filter);
        if (filter.departmentId() == null) {
            return costs;
        }
        Map<Long, JobInfo> known = jobs.findByIds(costs.stream().map(RecruitmentCostRecord::getJobId)
                .filter(Objects::nonNull).distinct().toList());
        return costs.stream().filter(cost -> known.containsKey(cost.getJobId())
                && filter.departmentId().equals(known.get(cost.getJobId()).departmentId())).toList();
    }

    private RecruitmentCostRecord load(Long id, CurrentUser user) {
        RecruitmentCostRecord record = mapper.findById(id);
        if (record == null) {
            throw new ResourceNotFoundException("Recruitment cost not found: " + id);
        }
        ensureAllowed(record.getJobId(), user);
        return record;
    }

    private JobInfo fill(RecruitmentCostRecord record, Cost cost, CurrentUser user) {
        ensureAllowed(cost.jobId(), user);
        if (cost.date().isAfter(LocalDate.now(clock.withZone(ClockConfiguration.BUSINESS_ZONE)))) {
            throw new IllegalArgumentException("Date must not be in the future");
        }
        JobInfo job = cost.jobId() == null ? null : jobs.findById(cost.jobId())
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + cost.jobId()));
        record.setCostDate(cost.date());
        record.setAmount(cost.amount());
        record.setSource(cost.source() == null || cost.source().isBlank() ? null
                : RecruitmentMetrics.label(cost.source()));
        record.setJobId(cost.jobId());
        record.setDescription(cost.description() == null || cost.description().isBlank() ? null
                : cost.description().trim());
        record.setUpdatedAt(clock.instant());
        record.setUpdatedBy(user.actor());
        return job;
    }

    private void ensureAllowed(Long jobId, CurrentUser user) {
        if (!user.hasRole(Roles.ADMIN)
                && (jobId == null || !jobs.findJobIdsAssignedTo(user.userId()).contains(jobId))) {
            throw new AccessDeniedException("You can only change the costs of your own jobs");
        }
    }

    private static RecruitmentCostResponse response(RecruitmentCostRecord cost, JobInfo job) {
        return new RecruitmentCostResponse(cost.getId(), cost.getCostDate(), cost.getAmount(), cost.getSource(),
                cost.getJobId(), job == null ? null : job.title(), cost.getDescription());
    }
}
