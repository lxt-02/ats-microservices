package com.ats.shared.audit;

/** Where audit entries go, in the transaction of the change. */
public interface AuditTrail {

    void record(AuditEntry entry);
}
