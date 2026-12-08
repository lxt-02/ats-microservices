package com.ats.auth.infrastructure.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.Set;

/** {@code linkedin.oauth.*}: "Sign In with LinkedIn using OpenID Connect". */
@Component
@ConfigurationProperties(prefix = "linkedin.oauth")
public class LinkedInOAuthProperties {

    private String clientId;
    private String clientSecret;
    private String redirectUri;
    private Set<String> allowedRedirectUris = new LinkedHashSet<>();
    private String scopes = "openid profile email";
    private String authorizationUri = "https://www.linkedin.com/oauth/v2/authorization";
    private String tokenUri = "https://www.linkedin.com/oauth/v2/accessToken";
    private String userInfoUri = "https://api.linkedin.com/v2/userinfo";
    private Duration connectTimeout = Duration.ofSeconds(3);
    private Duration readTimeout = Duration.ofSeconds(5);

    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = blankToNull(clientId); }
    public String getClientSecret() { return clientSecret; }
    public void setClientSecret(String clientSecret) { this.clientSecret = blankToNull(clientSecret); }
    public String getRedirectUri() { return redirectUri; }
    public void setRedirectUri(String redirectUri) { this.redirectUri = blankToNull(redirectUri); }
    public Set<String> getAllowedRedirectUris() { return allowedRedirectUris; }
    public void setAllowedRedirectUris(Set<String> uris) {
        this.allowedRedirectUris = new LinkedHashSet<>();
        if (uris != null) {
            uris.stream().map(LinkedInOAuthProperties::blankToNull).filter(java.util.Objects::nonNull)
                    .forEach(this.allowedRedirectUris::add);
        }
    }
    public String getScopes() { return scopes; }
    public void setScopes(String scopes) { if (blankToNull(scopes) != null) { this.scopes = scopes.replace(',', ' ').trim(); } }
    public String getAuthorizationUri() { return authorizationUri; }
    public void setAuthorizationUri(String uri) { if (blankToNull(uri) != null) { this.authorizationUri = uri.trim(); } }
    public String getTokenUri() { return tokenUri; }
    public void setTokenUri(String uri) { if (blankToNull(uri) != null) { this.tokenUri = uri.trim(); } }
    public String getUserInfoUri() { return userInfoUri; }
    public void setUserInfoUri(String uri) { if (blankToNull(uri) != null) { this.userInfoUri = uri.trim(); } }
    public Duration getConnectTimeout() { return connectTimeout; }
    public void setConnectTimeout(Duration connectTimeout) { this.connectTimeout = connectTimeout; }
    public Duration getReadTimeout() { return readTimeout; }
    public void setReadTimeout(Duration readTimeout) { this.readTimeout = readTimeout; }

    /** The default redirect URI plus the extra allowed ones. */
    public Set<String> effectiveAllowedRedirectUris() {
        Set<String> all = new LinkedHashSet<>(allowedRedirectUris);
        if (redirectUri != null) {
            all.add(redirectUri);
        }
        return all;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
