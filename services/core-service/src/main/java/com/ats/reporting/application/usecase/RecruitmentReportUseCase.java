package com.ats.reporting.application.usecase;

import com.ats.job.application.contract.JobDirectory;
import com.ats.organization.application.contract.DepartmentDirectory;
import com.ats.reporting.application.port.out.ReportExporter;
import com.ats.reporting.application.port.out.ReportingReadQuery;
import com.ats.reporting.application.query.ReportFilter;
import com.ats.reporting.application.response.PipelineReportResponse;
import com.ats.reporting.application.response.ReportFile;
import com.ats.reporting.application.response.SourceReportResponse;
import com.ats.reporting.domain.service.RecruitmentMetrics;
import com.ats.reporting.domain.valueobject.ApplicationFact;
import com.ats.reporting.infrastructure.persistence.RecruitmentCostRecord;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.Roles;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * UC-03.5 Extract Recruitment Reports and UC-03.6 Sourcing UTM Metrics. Recruiters and hiring managers see the
 * jobs assigned to them (BRULE-01 / BRULE-05), admins every job.
 */
@Service
public class RecruitmentReportUseCase {

    public enum GroupBy { SOURCE, MEDIUM, CAMPAIGN }

    public enum Format { XLSX, PDF, CSV }

    private static final int MAX_RANGE_DAYS = 3660;

    private final ReportingReadQuery readQuery;
    private final JobDirectory jobs;
    private final DepartmentDirectory departments;
    private final RecruitmentCostUseCase costs;
    private final ReportExporter exporter;
    private final Clock clock;

    public RecruitmentReportUseCase(ReportingReadQuery readQuery, JobDirectory jobs, DepartmentDirectory departments,
                                    RecruitmentCostUseCase costs, ReportExporter exporter, Clock clock) {
        this.readQuery = readQuery;
        this.jobs = jobs;
        this.departments = departments;
        this.costs = costs;
        this.exporter = exporter;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PipelineReportResponse pipeline(Long jobId, Long departmentId, LocalDate from, LocalDate to,
                                           CurrentUser user) {
        ReportFilter filter = filter(jobId, departmentId, from, to, user);
        return pipeline(filter, facts(filter), costs.find(filter));
    }

    @Transactional(readOnly = true)
    public SourceReportResponse sources(Long jobId, Long departmentId, LocalDate from, LocalDate to, GroupBy groupBy,
                                        CurrentUser user) {
        ReportFilter filter = filter(jobId, departmentId, from, to, user);
        return sources(facts(filter), groupBy == null ? GroupBy.SOURCE : groupBy, costs.find(filter));
    }

    /** Non-UI function 18: the report as a file to share offline with the HR Director. */
    @Transactional(readOnly = true)
    public ReportFile export(Long jobId, Long departmentId, LocalDate from, LocalDate to, Format format,
                             CurrentUser user) {
        ReportFilter filter = filter(jobId, departmentId, from, to, user);
        List<ApplicationFact> facts = facts(filter);
        List<RecruitmentCostRecord> spent = costs.find(filter);
        PipelineReportResponse pipeline = pipeline(filter, facts, spent);
        SourceReportResponse sources = sources(facts, GroupBy.SOURCE, spent);
        String name = "recruitment-report-" + LocalDate.now(clock.withZone(ClockConfiguration.BUSINESS_ZONE));
        return switch (format) {
            case CSV -> new ReportFile(name + ".csv", "text/csv; charset=UTF-8", exporter.csv(pipeline, sources));
            case PDF -> new ReportFile(name + ".pdf", "application/pdf", exporter.pdf(pipeline, sources));
            case XLSX -> new ReportFile(name + ".xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    exporter.xlsx(pipeline, sources));
        };
    }

    private List<ApplicationFact> facts(ReportFilter filter) {
        if (filter.jobIds() != null && filter.jobIds().isEmpty()) {
            return List.of();
        }
        return readQuery.facts(filter);
    }

    private PipelineReportResponse pipeline(ReportFilter filter, List<ApplicationFact> facts,
                                            List<RecruitmentCostRecord> spent) {
        long total = facts.size();
        Map<String, Long> funnel = RecruitmentMetrics.funnel(facts);
        List<PipelineReportResponse.FunnelStage> stages = new ArrayList<>();
        funnel.forEach((stage, count) -> stages.add(new PipelineReportResponse.FunnelStage(stage,
                RecruitmentMetrics.LABELS.get(stage), count, RecruitmentMetrics.rate(count, total))));
        List<PipelineReportResponse.Conversion> conversions = RecruitmentMetrics.CONVERSIONS.stream()
                .map(c -> new PipelineReportResponse.Conversion(c[0], c[1], funnel.get(c[2]), funnel.get(c[3]),
                        RecruitmentMetrics.rate(funnel.get(c[3]), funnel.get(c[2])))).toList();
        Map<Long, Long> teams = RecruitmentMetrics.teamAssignments(facts);
        Map<Long, String> names = departments.findNames(teams.keySet());
        List<PipelineReportResponse.TeamAssignment> assignments = teams.entrySet().stream()
                .map(e -> new PipelineReportResponse.TeamAssignment(e.getKey(), names.get(e.getKey()), e.getValue()))
                .sorted((a, b) -> Long.compare(b.candidates(), a.candidates())).toList();
        BigDecimal cost = total(spent);
        OptionalDouble days = RecruitmentMetrics.averageDaysToHire(facts);
        return new PipelineReportResponse(new PipelineReportResponse.Filter(filter.jobId(), filter.departmentId(),
                filter.from(), filter.to()), total, stages, conversions, RecruitmentMetrics.outcomes(facts),
                days.isPresent() ? days.getAsDouble() : null, cost,
                RecruitmentMetrics.costPerHire(cost, funnel.get("HIRED")), assignments, clock.instant());
    }

    private static SourceReportResponse sources(List<ApplicationFact> facts, GroupBy groupBy,
                                                List<RecruitmentCostRecord> spent) {
        Function<ApplicationFact, String> key = switch (groupBy) {
            case SOURCE -> RecruitmentMetrics::sourceKey;
            case MEDIUM -> fact -> RecruitmentMetrics.label(fact.utmMedium());
            case CAMPAIGN -> fact -> fact.utmCampaign() == null || fact.utmCampaign().isBlank() ? "(none)"
                    : fact.utmCampaign().trim();
        };
        Map<String, List<RecruitmentCostRecord>> bySource = spent.stream().filter(cost -> cost.getSource() != null)
                .collect(Collectors.groupingBy(RecruitmentCostRecord::getSource, TreeMap::new, Collectors.toList()));
        List<SourceReportResponse.Row> rows = new ArrayList<>();
        RecruitmentMetrics.bySource(facts, key).forEach(s -> {
            List<RecruitmentCostRecord> costs = bySource.remove(s.source());
            BigDecimal cost = groupBy == GroupBy.SOURCE ? total(costs == null ? List.of() : costs) : null;
            rows.add(new SourceReportResponse.Row(s.source(), s.applications(), s.cvPassed(), s.interviewed(),
                    s.offered(), s.hired(), s.cvPassRate(), s.hireRate(), cost,
                    RecruitmentMetrics.costPerHire(cost, s.hired())));
        });
        if (groupBy == GroupBy.SOURCE) {
            // Money spent on a source that has not brought any application yet
            bySource.forEach((source, costs) -> rows.add(new SourceReportResponse.Row(source, 0, 0, 0, 0, 0,
                    RecruitmentMetrics.rate(0, 0), RecruitmentMetrics.rate(0, 0), total(costs), null)));
        }
        return new SourceReportResponse(groupBy.name(), rows);
    }

    private static BigDecimal total(List<RecruitmentCostRecord> costs) {
        return costs.stream().map(RecruitmentCostRecord::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private ReportFilter filter(Long jobId, Long departmentId, LocalDate from, LocalDate to, CurrentUser user) {
        if (from != null && to != null && (to.isBefore(from) || from.plusDays(MAX_RANGE_DAYS).isBefore(to))) {
            throw new IllegalArgumentException("Choose a valid date range (from ≤ to, at most 10 years)");
        }
        Set<Long> scope = null;
        if (!user.hasRole(Roles.ADMIN)) {
            scope = jobs.findJobIdsAssignedTo(user.userId());
            if (jobId != null && !scope.contains(jobId)) {
                throw new AccessDeniedException("You do not have access to this job");
            }
        }
        return new ReportFilter(scope, jobId, departmentId, from, to,
                from == null ? null : from.atStartOfDay(ClockConfiguration.BUSINESS_ZONE).toInstant(),
                to == null ? null : to.plusDays(1).atStartOfDay(ClockConfiguration.BUSINESS_ZONE).toInstant());
    }
}
