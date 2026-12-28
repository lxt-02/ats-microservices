package com.ats.audit.api.controller;

import com.ats.audit.application.query.AuditLogQuery;
import com.ats.audit.application.response.AuditLogResponse;
import com.ats.audit.application.service.AuditLog;
import com.ats.shared.audit.AuditEntry.Action;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import com.ats.shared.web.PageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;

/** {@code from} and {@code to} are days in GMT+7, both included. */
@RestController
@RequestMapping("/api/v1/audit-logs")
@RequiresPermission(Permissions.AUDIT_LOG_VIEW)
public class AuditLogController extends BaseController {

    private static final int MAX_SIZE = 50;

    private final AuditLog auditLog;

    public AuditLogController(AuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @GetMapping
    public ApiResponse<PageResponse<AuditLogResponse>> list(@RequestParam(required = false) String entityType,
                                                            @RequestParam(required = false) Long entityId,
                                                            @RequestParam(required = false) Action action,
                                                            @RequestParam(required = false) Long userId,
                                                            @RequestParam(required = false) LocalDate from,
                                                            @RequestParam(required = false) LocalDate to,
                                                            @RequestParam(defaultValue = "1") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        return ok(auditLog.find(new AuditLogQuery(entityType, entityId, action, userId,
                from == null ? null : startOf(from), to == null ? null : startOf(to.plusDays(1))),
                Math.max(1, page), Math.clamp(size, 1, MAX_SIZE)));
    }

    private static Instant startOf(LocalDate day) {
        return day.atStartOfDay(ClockConfiguration.BUSINESS_ZONE).toInstant();
    }
}
