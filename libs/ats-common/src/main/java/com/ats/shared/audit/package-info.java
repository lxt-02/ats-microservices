/**
 * System-wide audit log (SRS entity 18). {@link com.ats.shared.audit.AuditInterceptor} notices every change of an
 * audited table, so the modules do nothing themselves. core-service keeps the log; other services send their entries as
 * events.
 */
package com.ats.shared.audit;
