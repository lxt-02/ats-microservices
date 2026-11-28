package com.ats.reporting.domain;

import com.ats.reporting.domain.service.RecruitmentMetrics;
import com.ats.reporting.domain.valueobject.ApplicationFact;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RecruitmentMetricsTest {

    private static final Instant T0 = Instant.parse("2026-10-01T03:00:00Z");

    private static ApplicationFact fact(long id, String utm, String status, Set<String> reached, Long team,
                                        Instant hiredAt) {
        return new ApplicationFact(id, 1L, "CAREER_SITE", utm, null, null, status, T0, team != null, team, reached,
                hiredAt);
    }

    private final List<ApplicationFact> facts = List.of(
            fact(1, "linkedin", "HIRED", Set.of("NEW", "CV_SCREENING", "CV_PASSED", "TECHNICAL_INTERVIEW",
                    "TECH_PASSED", "HM_INTERVIEW", "OFFERED", "HIRED"), 7L, T0.plus(Duration.ofDays(20))),
            fact(2, "LinkedIn", "REJECTED", Set.of("NEW", "CV_SCREENING", "REJECTED"), null, null),
            fact(3, null, "TECHNICAL_INTERVIEW", Set.of("NEW"), null, null), // older data: states implied
            fact(4, "topcv", "NEW", Set.of("NEW"), null, null));

    @Test
    void funnelAndConversions() {
        Map<String, Long> funnel = RecruitmentMetrics.funnel(facts);
        assertEquals(4, funnel.get("NEW"));
        assertEquals(3, funnel.get("CV_SCREENING"));
        assertEquals(2, funnel.get("CV_PASSED"));
        assertEquals(2, funnel.get("TECHNICAL_INTERVIEW"));
        assertEquals(1, funnel.get("HIRED"));
        assertEquals(new BigDecimal("50.0"), RecruitmentMetrics.rate(funnel.get("CV_PASSED"), funnel.get("NEW")));
        assertNull(RecruitmentMetrics.rate(1, 0));
        assertEquals(Map.of("IN_PROGRESS", 2L, "HIRED", 1L, "REJECTED", 1L, "OFFER_DECLINED", 0L, "TRANSFERRED", 0L),
                RecruitmentMetrics.outcomes(facts));
        assertEquals(20.0, RecruitmentMetrics.averageDaysToHire(facts).getAsDouble());
        assertEquals(Map.of(7L, 1L), RecruitmentMetrics.teamAssignments(facts));
    }

    @Test
    void sourcesAreGroupedCaseInsensitivelyWithDirectAsFallback() {
        List<RecruitmentMetrics.SourceStats> stats = RecruitmentMetrics.bySource(facts, RecruitmentMetrics::sourceKey);
        assertEquals("Linkedin", stats.get(0).source());
        assertEquals(2, stats.get(0).applications());
        assertEquals(1, stats.get(0).hired());
        assertEquals(new BigDecimal("50.0"), stats.get(0).hireRate());
        assertEquals(List.of("Linkedin", "Career Site", "Topcv"),
                stats.stream().map(RecruitmentMetrics.SourceStats::source).toList());
    }
}
