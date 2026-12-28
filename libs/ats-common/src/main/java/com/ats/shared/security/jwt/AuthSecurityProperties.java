package com.ats.shared.security.jwt;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** Paths under /api/ that do not need an access token (prefix match). */
@Component
@ConfigurationProperties(prefix = "ats.security")
public class AuthSecurityProperties {

    private static final String API_PREFIX = "/api/";

    private List<String> publicPaths = new ArrayList<>(List.of(
            "/api/v1/auth/google/",
            "/api/v1/auth/refresh",
            "/api/v1/auth/logout",
            "/api/v1/auth/linkedin/",
            "/api/v1/auth/register",
            "/api/v1/auth/login",
            "/api/v1/auth/password/",
            "/api/v1/auth/email/verify",
            "/api/v1/public/"
    ));

    /** Whether a path, or the path pattern of an endpoint, is only for signed-in users. */
    public boolean needsToken(String path) {
        return path.startsWith(API_PREFIX) && publicPaths.stream().noneMatch(path::startsWith);
    }

    public List<String> getPublicPaths() {
        return publicPaths;
    }

    public void setPublicPaths(List<String> publicPaths) {
        this.publicPaths = publicPaths == null ? new ArrayList<>() : new ArrayList<>(publicPaths);
    }
}
