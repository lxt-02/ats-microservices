package com.ats.matching.domain.valueobject;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * SRS 3.9.2: 60 for the required skills, 20 for the preferred ones, 20 for the experience. The weight of a part the
 * job does not use is shared between the others in proportion to theirs. {@code score} is null for a job without any
 * requirement. {@code incomplete}: the experience counts but could not be read.
 *
 * @param total   skills the job asks for, or months of experience
 * @param matched what the candidate has of them
 */
public record MatchScore(Integer score, boolean incomplete, List<Part> parts, List<Long> matchedSkillIds,
                         List<Long> missingSkillIds, Integer experienceMonths, int minExperienceYears) {

    /** Raise it with every change of the formula: each score keeps the version it was calculated with. */
    public static final int FORMULA_VERSION = 1;

    private static final int MAX = 100;
    private static final int MONTHS_PER_YEAR = 12;

    public enum PartType {
        REQUIRED_SKILLS(60), PREFERRED_SKILLS(20), EXPERIENCE(20);

        private final int weight;

        PartType(int weight) {
            this.weight = weight;
        }
    }

    /** {@code weight} is what the part can add to this score, {@code points} what it adds; both rounded to 0.1. */
    public record Part(PartType type, int matched, int total, BigDecimal weight, BigDecimal points) {
    }

    private record Share(PartType type, int matched, int total) {
    }

    public static MatchScore calculate(Set<Long> requiredSkills, Set<Long> preferredSkills, int minExperienceYears,
                                       Set<Long> candidateSkills, Integer experienceMonths) {
        List<Share> shares = new ArrayList<>();
        shares.add(new Share(PartType.REQUIRED_SKILLS, common(requiredSkills, candidateSkills), requiredSkills.size()));
        shares.add(new Share(PartType.PREFERRED_SKILLS, common(preferredSkills, candidateSkills),
                preferredSkills.size()));
        int minMonths = minExperienceYears * MONTHS_PER_YEAR;
        int months = experienceMonths == null ? 0 : experienceMonths;
        shares.add(new Share(PartType.EXPERIENCE, Math.min(months, minMonths), minMonths));
        shares.removeIf(share -> share.total() == 0);

        Set<Long> matched = new TreeSet<>(requiredSkills);
        matched.addAll(preferredSkills);
        Set<Long> missing = new TreeSet<>(matched);
        matched.retainAll(candidateSkills);
        missing.removeAll(candidateSkills);
        return new MatchScore(shares.isEmpty() ? null : score(shares), minMonths > 0 && experienceMonths == null,
                parts(shares), List.copyOf(matched), List.copyOf(missing), experienceMonths, minExperienceYears);
    }

    /** With whole numbers only, so that exactly half a point is always rounded up. */
    private static int score(List<Share> shares) {
        long totals = shares.stream().mapToLong(Share::total).reduce(1, Math::multiplyExact);
        long numerator = shares.stream()
                .mapToLong(share -> share.type().weight * share.matched() * (totals / share.total())).sum() * MAX;
        long denominator = totals * weights(shares);
        return (int) ((2 * numerator + denominator) / (2 * denominator));
    }

    private static List<Part> parts(List<Share> shares) {
        int weights = weights(shares);
        return shares.stream().map(share -> new Part(share.type(), share.matched(), share.total(),
                divide((long) share.type().weight * MAX, weights),
                divide((long) share.type().weight * MAX * share.matched(), (long) weights * share.total()))).toList();
    }

    private static BigDecimal divide(long value, long by) {
        return BigDecimal.valueOf(value).divide(BigDecimal.valueOf(by), 1, RoundingMode.HALF_UP);
    }

    private static int weights(List<Share> shares) {
        return shares.stream().mapToInt(share -> share.type().weight).sum();
    }

    private static int common(Set<Long> asked, Set<Long> available) {
        return (int) asked.stream().filter(available::contains).count();
    }

    public int requiredMatched() {
        return parts.stream().filter(part -> part.type() == PartType.REQUIRED_SKILLS).map(Part::matched)
                .filter(Objects::nonNull).findFirst().orElse(0);
    }
}
