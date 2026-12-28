package com.ats.reporting.domain.service;

import com.ats.reporting.domain.valueobject.ApplicationFact;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Function;

/**
 * Funnel, conversion rates and source effectiveness from application facts (non-UI function 17). The pipeline
 * cannot skip a state (BRULE-12), so reaching a stage implies having passed the earlier ones.
 */
public final class RecruitmentMetrics {

    /** Main line of the pipeline, in order. */
    public static final List<String> FUNNEL = List.of("NEW", "CV_SCREENING", "CV_PASSED", "TECHNICAL_INTERVIEW",
            "TECH_PASSED", "HM_INTERVIEW", "OFFERED", "HIRED");

    public static final Map<String, String> LABELS = Map.of(
            "NEW", "Applied", "CV_SCREENING", "CV Screening", "CV_PASSED", "CV Passed",
            "TECHNICAL_INTERVIEW", "Technical Interview", "TECH_PASSED", "Technical Passed",
            "HM_INTERVIEW", "HM Interview", "OFFERED", "Offered", "HIRED", "Hired");

    /** SRS conversion rates: [key, label, from stage, to stage]. */
    public static final List<String[]> CONVERSIONS = List.of(
            new String[]{"APPLICATION_TO_CV_PASS", "Application → CV Pass", "NEW", "CV_PASSED"},
            new String[]{"CV_PASS_TO_TECHNICAL", "CV Pass → Technical Interview", "CV_PASSED", "TECHNICAL_INTERVIEW"},
            new String[]{"TECHNICAL_TO_TECH_PASS", "Technical Interview → Technical Pass", "TECHNICAL_INTERVIEW",
                    "TECH_PASSED"},
            new String[]{"TECH_PASS_TO_HM", "Technical Pass → HM Interview", "TECH_PASSED", "HM_INTERVIEW"},
            new String[]{"HM_TO_OFFER", "HM Interview → Offer", "HM_INTERVIEW", "OFFERED"},
            new String[]{"OFFER_TO_HIRE", "Offer → Hire", "OFFERED", "HIRED"},
            new String[]{"OVERALL", "Overall (Application → Hire)", "NEW", "HIRED"});

    private RecruitmentMetrics() {
    }

    /** Index of the furthest main-line stage the application reached (0 = applied). */
    public static int furthestStage(ApplicationFact fact) {
        int furthest = 0;
        for (String status : fact.reachedStatuses()) {
            furthest = Math.max(furthest, FUNNEL.indexOf(status));
        }
        return Math.max(furthest, FUNNEL.indexOf(fact.status()));
    }

    public static boolean reached(ApplicationFact fact, String stage) {
        return furthestStage(fact) >= FUNNEL.indexOf(stage);
    }

    /** Number of applications that reached each funnel stage. */
    public static Map<String, Long> funnel(Collection<ApplicationFact> facts) {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String stage : FUNNEL) {
            counts.put(stage, facts.stream().filter(fact -> reached(fact, stage)).count());
        }
        return counts;
    }

    /** {@code part / whole} as a percentage with one decimal; null when nothing to divide by. */
    public static BigDecimal rate(long part, long whole) {
        if (whole == 0) {
            return null;
        }
        return BigDecimal.valueOf(part * 100.0 / whole).setScale(1, RoundingMode.HALF_UP);
    }

    public static Map<String, Long> outcomes(Collection<ApplicationFact> facts) {
        Map<String, Long> outcomes = new LinkedHashMap<>();
        outcomes.put("IN_PROGRESS", facts.stream().filter(f -> !isClosed(f.status())).count());
        outcomes.put("HIRED", count(facts, "HIRED"));
        outcomes.put("REJECTED", count(facts, "REJECTED"));
        outcomes.put("OFFER_DECLINED", count(facts, "OFFER_DECLINED"));
        outcomes.put("TRANSFERRED", count(facts, "TRANSFERRED"));
        return outcomes;
    }

    /** Average days from application to hire, one decimal; empty when nobody was hired. */
    public static OptionalDouble averageDaysToHire(Collection<ApplicationFact> facts) {
        OptionalDouble average = facts.stream().filter(f -> f.hiredAt() != null && f.appliedAt() != null)
                .mapToDouble(f -> Duration.between(f.appliedAt(), f.hiredAt()).toMinutes() / 1440.0).average();
        return average.isPresent()
                ? OptionalDouble.of(BigDecimal.valueOf(average.getAsDouble()).setScale(1, RoundingMode.HALF_UP)
                .doubleValue())
                : average;
    }

    /** Team assignment distribution (UC-03.5): approved candidates per assigned team. */
    public static Map<Long, Long> teamAssignments(Collection<ApplicationFact> facts) {
        Map<Long, Long> teams = new LinkedHashMap<>();
        facts.stream().filter(f -> f.hmApproved() && f.assignedDepartmentId() != null)
                .forEach(f -> teams.merge(f.assignedDepartmentId(), 1L, Long::sum));
        return teams;
    }

    /** UC-03.6: candidates grouped by where they came from. */
    public static List<SourceStats> bySource(Collection<ApplicationFact> facts, Function<ApplicationFact, String> key) {
        Map<String, List<ApplicationFact>> groups = new LinkedHashMap<>();
        for (ApplicationFact fact : facts) {
            groups.computeIfAbsent(key.apply(fact), k -> new ArrayList<>()).add(fact);
        }
        List<SourceStats> stats = new ArrayList<>();
        groups.forEach((source, group) -> {
            long applications = group.size();
            long cvPassed = group.stream().filter(f -> reached(f, "CV_PASSED")).count();
            long interviewed = group.stream().filter(f -> reached(f, "TECHNICAL_INTERVIEW")).count();
            long offered = group.stream().filter(f -> reached(f, "OFFERED")).count();
            long hired = group.stream().filter(f -> reached(f, "HIRED")).count();
            stats.add(new SourceStats(source, applications, cvPassed, interviewed, offered, hired,
                    rate(cvPassed, applications), rate(hired, applications)));
        });
        stats.sort((a, b) -> Long.compare(b.applications(), a.applications()));
        return stats;
    }

    /** Source of an application: utm_source, else the declared source, else "Direct" (case-insensitive). */
    /** Rounded to whole VND; null without a hire or a cost. */
    public static BigDecimal costPerHire(BigDecimal cost, long hired) {
        return cost == null || cost.signum() == 0 || hired == 0 ? null
                : cost.divide(BigDecimal.valueOf(hired), 0, RoundingMode.HALF_UP);
    }

    public static String sourceKey(ApplicationFact fact) {
        return label(fact.utmSource() != null ? fact.utmSource() : fact.source());
    }

    public static String label(String value) {
        if (value == null || value.isBlank()) {
            return "Direct";
        }
        StringBuilder label = new StringBuilder();
        for (String word : value.trim().toLowerCase(Locale.ROOT).split("[_\\s]+")) {
            if (!word.isEmpty()) {
                label.append(label.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0)))
                        .append(word.substring(1));
            }
        }
        return label.toString();
    }

    public record SourceStats(String source, long applications, long cvPassed, long interviewed, long offered,
                              long hired, BigDecimal cvPassRate, BigDecimal hireRate) {
    }

    private static boolean isClosed(String status) {
        return List.of("HIRED", "REJECTED", "OFFER_DECLINED", "TRANSFERRED").contains(status);
    }

    private static long count(Collection<ApplicationFact> facts, String status) {
        return facts.stream().filter(f -> status.equals(f.status())).count();
    }
}
