package com.ats.shared.security.jwt;

import com.ats.shared.exception.AuthenticationFailedException;
import com.ats.shared.exception.ExternalServiceException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.SecurityErrors;
import com.ats.shared.security.access.AccessAuthorities;
import com.ats.shared.security.access.AccessGrants;
import com.ats.shared.security.access.AccessGrantsReader;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Authenticates every /api/** request except the public paths. A valid {@code Authorization: Bearer <ATS access token>}
 * says who the caller is; what they may do comes from {@link AccessGrantsReader} on every request and not from the token,
 * so a changed role or a locked account counts at once. Identity is never read from client headers.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtVerifier jwtVerifier;
    private final AccessGrantsReader grants;
    private final AuthSecurityProperties properties;
    private final SecurityErrors errors;

    public JwtAuthenticationFilter(JwtVerifier jwtVerifier, AccessGrantsReader grants,
                                   AuthSecurityProperties properties, SecurityErrors errors) {
        this.jwtVerifier = jwtVerifier;
        this.grants = grants;
        this.properties = properties;
        this.errors = errors;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !properties.needsToken(request.getRequestURI().substring(request.getContextPath().length()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            errors.write(response, HttpStatus.UNAUTHORIZED, "Authentication is required");
            return;
        }
        Long userId;
        Optional<AccessGrants> current;
        try {
            userId = jwtVerifier.verifyAccessToken(authorization.substring(BEARER_PREFIX.length()).trim()).userId();
            current = grants.read(userId);
        } catch (AuthenticationFailedException ex) {
            errors.write(response, HttpStatus.UNAUTHORIZED, "Access token is invalid or expired");
            return;
        } catch (ExternalServiceException ex) {
            log.error("Could not read the permissions of the caller", ex);
            errors.write(response, HttpStatus.SERVICE_UNAVAILABLE, "Service is temporarily unavailable");
            return;
        }
        if (current.isEmpty()) {
            errors.write(response, HttpStatus.UNAUTHORIZED, "The account is not active");
            return;
        }
        CurrentUser user = new CurrentUser(userId, current.get().roles());
        request.setAttribute(CurrentUser.REQUEST_ATTRIBUTE, user);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null,
                AccessAuthorities.of(current.get())));
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }
}
