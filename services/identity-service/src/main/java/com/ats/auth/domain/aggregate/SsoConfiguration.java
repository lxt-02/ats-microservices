package com.ats.auth.domain.aggregate;

import com.ats.auth.domain.enums.SsoProviderType;
import com.ats.auth.domain.exception.SsoConfigurationRuleViolation;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

public class SsoConfiguration {

    private static final Set<String> DEFAULT_SCOPES = Set.of("openid", "profile", "email");
    private static final Pattern SECRET_NAME = Pattern.compile("ATS_SSO_[A-Z0-9_]{1,100}");

    private final Long id;
    private final SsoProviderType providerType;
    private String clientId;
    private String clientSecretRef;
    private String issuerUri;
    private String redirectUri;
    private Set<String> scopes;
    private boolean active;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private String updatedBy;
    private boolean deleted;
    private Instant deletedAt;

    private SsoConfiguration(Long id, SsoProviderType providerType, String clientId, String clientSecretRef,
                             String issuerUri, String redirectUri, Set<String> scopes, boolean active,
                             Instant createdAt, Instant updatedAt, String createdBy, String updatedBy,
                             boolean deleted, Instant deletedAt) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("SSO configuration id must be positive");
        }
        this.id = id;
        this.providerType = Objects.requireNonNull(providerType, "SSO provider type is required");
        this.clientId = requireText(clientId, "Client id is required");
        this.clientSecretRef = clientSecretRef;
        this.issuerUri = requireText(issuerUri, "Issuer URI is required");
        this.redirectUri = normalizeNullable(redirectUri);
        this.scopes = normalizeScopes(scopes);
        this.active = active;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.createdBy = normalizeNullable(createdBy);
        this.updatedBy = normalizeNullable(updatedBy);
        this.deleted = deleted;
        this.deletedAt = deletedAt;
    }

    public static SsoConfiguration create(SsoProviderType providerType, String clientId, String clientSecretRef,
                                          String issuerUri, String redirectUri, Set<String> scopes,
                                          String createdBy) {
        Instant now = Instant.now();
        return new SsoConfiguration(null, providerType, clientId, secretName(clientSecretRef), issuer(issuerUri),
                redirectUri, scopes, true, now, now, createdBy, createdBy, false, null);
    }

    public static SsoConfiguration restore(Long id, SsoProviderType providerType, String clientId,
                                           String clientSecretRef, String issuerUri, String redirectUri,
                                           Set<String> scopes, boolean active, Instant createdAt,
                                           Instant updatedAt, String createdBy, String updatedBy,
                                           boolean deleted, Instant deletedAt) {
        return new SsoConfiguration(id, providerType, clientId, clientSecretRef, issuerUri, redirectUri,
                scopes, active, createdAt, updatedAt, createdBy, updatedBy, deleted, deletedAt);
    }

    public void updateClient(String clientId, String clientSecretRef, String updatedBy) {
        ensureNotDeleted();
        this.clientId = requireText(clientId, "Client id is required");
        this.clientSecretRef = secretName(clientSecretRef);
        markUpdated(updatedBy);
    }

    public void updateIssuer(String issuerUri, String updatedBy) {
        ensureNotDeleted();
        this.issuerUri = issuer(issuerUri);
        markUpdated(updatedBy);
    }

    public void updateRedirectAndScopes(String redirectUri, Set<String> scopes, String updatedBy) {
        ensureNotDeleted();
        this.redirectUri = normalizeNullable(redirectUri);
        this.scopes = normalizeScopes(scopes);
        markUpdated(updatedBy);
    }

    public void activate(String updatedBy) {
        ensureNotDeleted();
        this.active = true;
        markUpdated(updatedBy);
    }

    public void deactivate(String updatedBy) {
        ensureNotDeleted();
        this.active = false;
        markUpdated(updatedBy);
    }

    public void markDeleted(String updatedBy) {
        if (deleted) {
            return;
        }
        this.deleted = true;
        this.deletedAt = Instant.now();
        markUpdated(updatedBy);
    }

    private void ensureNotDeleted() {
        if (deleted) {
            throw SsoConfigurationRuleViolation.deletedCannotBeChanged();
        }
    }

    private void markUpdated(String updatedBy) {
        this.updatedAt = Instant.now();
        this.updatedBy = normalizeNullable(updatedBy);
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    /**
     * Secrets are never stored here (NFR-SEC-07), only the name of the environment variable that has them. The prefix
     * keeps other secrets of the system from being sent to an identity provider.
     */
    private static String secretName(String value) {
        String name = normalizeNullable(value);
        if (name != null && !SECRET_NAME.matcher(name).matches()) {
            throw SsoConfigurationRuleViolation.invalidSecretName();
        }
        return name;
    }

    /** Tokens and secrets are only sent over TLS, except to an identity provider on the same machine. */
    private static String issuer(String value) {
        String issuer = requireText(value, "Issuer URI is required").replaceAll("/+$", "");
        if (!issuer.startsWith("https://") && !issuer.matches("http://(localhost|127\\.0\\.0\\.1)(:\\d+)?(/.*)?")) {
            throw SsoConfigurationRuleViolation.insecureIssuer();
        }
        return issuer;
    }

    private static String normalizeNullable(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static Set<String> normalizeScopes(Set<String> values) {
        if (values == null || values.isEmpty()) {
            return DEFAULT_SCOPES;
        }

        // Without it a provider does not return an ID token
        Set<String> normalized = new LinkedHashSet<>(Set.of("openid"));
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                normalized.add(value.trim());
            }
        }

        return Collections.unmodifiableSet(normalized);
    }

    public Long getId() {
        return id;
    }

    public SsoProviderType getProviderType() {
        return providerType;
    }

    public String getClientId() {
        return clientId;
    }

    public String getClientSecretRef() {
        return clientSecretRef;
    }

    public String getIssuerUri() {
        return issuerUri;
    }

    public String getRedirectUri() {
        return redirectUri;
    }

    public Set<String> getScopes() {
        return scopes;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }
}
