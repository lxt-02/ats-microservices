package com.ats.shared.audit;

import com.ats.shared.security.CurrentUser;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Who is behind the current request; empty for scheduled jobs and events. */
public record AuditContext(Long userId, String ipAddress) {

    public static AuditContext current() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return new AuditContext(null, null);
        }
        CurrentUser user = (CurrentUser) attributes.getRequest().getAttribute(CurrentUser.REQUEST_ATTRIBUTE);
        return new AuditContext(user == null ? null : user.userId(), attributes.getRequest().getRemoteAddr());
    }
}
