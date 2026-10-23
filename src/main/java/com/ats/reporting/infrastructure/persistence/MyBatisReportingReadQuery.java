package com.ats.reporting.infrastructure.persistence;

import com.ats.reporting.application.port.out.ReportingReadQuery;
import com.ats.reporting.application.query.ReportFilter;
import com.ats.reporting.domain.valueobject.ApplicationFact;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class MyBatisReportingReadQuery implements ReportingReadQuery {

    private final ReportingMapper mapper;

    public MyBatisReportingReadQuery(ReportingMapper mapper) {
        this.mapper = mapper;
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
        return mapper.findApplications(filter).stream().map(row -> new ApplicationFact(row.getApplicationId(),
                row.getJobId(), row.getSource(), row.getUtmSource(), row.getUtmMedium(), row.getUtmCampaign(),
                row.getStatus(), row.getAppliedAt(), Boolean.TRUE.equals(row.getHmApproved()),
                row.getAssignedDepartmentId(), reached.getOrDefault(row.getApplicationId(), Set.of()),
                "HIRED".equals(row.getStatus()) ? hiredAt.get(row.getApplicationId()) : null)).toList();
    }
}
