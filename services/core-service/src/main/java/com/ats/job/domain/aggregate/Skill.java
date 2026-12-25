package com.ats.job.domain.aggregate;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Skill master data (e.g. Java, Project Management), grouped by category. No two skills share a name or an
 * alternative name.
 */
public class Skill {

    private static final int MAX_NAME = 150;
    private static final int MAX_ALTERNATIVES = 20;

    private final Long id;
    private final String name;
    private final String category;
    private List<String> alternativeNames;
    private final Instant createdAt;
    private final String createdBy;

    private Skill(Long id, String name, String category, List<String> alternativeNames, Instant createdAt,
                  String createdBy) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Skill name is required");
        }
        this.id = id;
        this.name = name.trim();
        this.category = category == null || category.isBlank() ? null : category.trim();
        this.alternativeNames = List.copyOf(alternativeNames);
        this.createdAt = createdAt;
        this.createdBy = createdBy;
    }

    public static Skill create(String name, String category, String actor, Instant now) {
        return new Skill(null, name, category, List.of(), now, actor);
    }

    public static Skill restore(Long id, String name, String category, List<String> alternativeNames,
                                Instant createdAt, String createdBy) {
        return new Skill(id, name, category, alternativeNames, createdAt, createdBy);
    }

    /** Blank and repeated names, and the name of the skill itself, are left out. */
    public void changeAlternativeNames(List<String> names) {
        Map<String, String> distinct = new LinkedHashMap<>();
        for (String value : names) {
            String trimmed = value == null ? "" : value.trim();
            if (trimmed.length() > MAX_NAME) {
                throw new IllegalArgumentException("Skill name must not exceed " + MAX_NAME + " characters");
            }
            if (!trimmed.isEmpty() && !trimmed.equalsIgnoreCase(name)) {
                distinct.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
            }
        }
        if (distinct.size() > MAX_ALTERNATIVES) {
            throw new IllegalArgumentException("A skill can have at most " + MAX_ALTERNATIVES + " alternative names");
        }
        alternativeNames = List.copyOf(distinct.values());
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public List<String> getAlternativeNames() {
        return alternativeNames;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }
}
