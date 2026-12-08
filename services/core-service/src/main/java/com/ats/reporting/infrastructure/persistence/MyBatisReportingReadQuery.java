package com.ats.reporting.infrastructure.persistence;

import com.ats.job.application.contract.JobDirectory;
import com.ats.job.application.contract.JobInfo;
import com.ats.reporting.application.port.out.ReportingReadQuery;
import com.ats.reporting.application.query.ReportFilter;
import com.ats.reporting.domain.valueobject.ApplicationFact;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Component
public class MyBatisReportingReadQuery implements ReportingReadQuery {

    private final ReportingMapper mapper;
    private final JobDirectory jobs;

    public MyBatisReportingReadQuery(ReportingMapper mapper, JobDirectory jobs) {
        this.mapper = mapper;
        this.jobs = jobs;
    }

    @Override
    public List<ApplicationFact> facts(ReportFilter filter) {
        Map<Long, Set<String>> reached = new HashMap<>();
        Map<Long, Instant> hiredAt = new HashMap<>();
        for (TransitionRow transition : mapper.findTransitions(filter)) {
            reached.computeIfAbsent(transition.getApplicationId(), id -> new HashSet<>()).add(transition.getToStatus());
            if ("HIRED".equals(transition.getToStatus())) {
                hiredAt.merge(transition.getApplicationId(), transition.getMovedAt(),
                        (a, b) -> a.isAfter(b) ? a : b);
            }
        }
        List<ApplicationRow> rows = mapper.findApplications(filter);
        // Jobs live in the Job service: drop applications of deleted jobs and apply the department filter here.
        Map<Long, JobInfo> jobInfo = jobs.findByIds(rows.stream().map(ApplicationRow::getJobId)
                .filter(Objects::nonNull).distinct().toList());
        return rows.stream().filter(row -> {
            JobInfo job = jobInfo.get(row.getJobId());
            return job != null && (filter.departmentId() == null || filter.departmentId().equals(job.departmentId()));
        }).map(row -> new ApplicationFact(row.getApplicationId(),
                row.getJobId(), row.getSource(), row.getUtmSource(), row.getUtmMedium(), row.getUtmCampaign(),
                row.getStatus(), row.getAppliedAt(), Boolean.TRUE.equals(row.getHmApproved()),
                row.getAssignedDepartmentId(), reached.getOrDefault(row.getApplicationId(), Set.of()),
                "HIRED".equals(row.getStatus()) ? hiredAt.get(row.getApplicationId()) : null)).toList();
    }
}
