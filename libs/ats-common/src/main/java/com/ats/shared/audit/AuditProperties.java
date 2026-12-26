package com.ats.shared.audit;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;
import java.util.Set;

/**
 * Settings {@code ats.audit.*}.
 *
 * @param entities  audited table to entity type, e.g. {@code jobs: JOB}
 * @param personal  tables about people: only states, numbers and dates of them are shown, so that erasing a candidate
 *                  (BRULE-28) does not have to touch the log
 * @param local     true in the service that keeps the log
 */
@ConfigurationProperties("ats.audit")
public record AuditProperties(Map<String, String> entities, Set<String> personal, boolean local) {

    public AuditProperties {
        entities = entities == null ? Map.of() : Map.copyOf(entities);
        personal = personal == null ? Set.of() : Set.copyOf(personal);
    }
}
