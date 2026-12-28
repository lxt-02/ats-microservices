package com.ats.shared.security.access;

import com.ats.shared.exception.AuthenticationFailedException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.jwt.AuthSecurityProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

/**
 * Enforces {@link RequiresPermission} before the controller method runs. An endpoint under {@code /api/} that is neither
 * public nor annotated is refused.
 */
public class PermissionInterceptor implements HandlerInterceptor {

    private final AuthSecurityProperties properties;

    public PermissionInterceptor(AuthSecurityProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        RequiresPermission rule = rule(method);
        if (rule == null
                && !properties.needsToken((String) request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE))) {
            return true;
        }
        if (request.getAttribute(CurrentUser.REQUEST_ATTRIBUTE) == null) {
            throw new AuthenticationFailedException("Authentication is required");
        }
        if (rule == null || !holds(rule.value())) {
            throw new AccessDeniedException("You do not have permission to perform this action");
        }
        return true;
    }

    static RequiresPermission rule(HandlerMethod method) {
        RequiresPermission rule = AnnotatedElementUtils.findMergedAnnotation(method.getMethod(),
                RequiresPermission.class);
        return rule != null ? rule
                : AnnotatedElementUtils.findMergedAnnotation(method.getBeanType(), RequiresPermission.class);
    }

    private static boolean holds(String permission) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> (AccessAuthorities.PERMISSION_PREFIX + permission).equals(authority.getAuthority()));
    }
}
