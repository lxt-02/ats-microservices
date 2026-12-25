package com.ats.sla.domain.enums;

public enum AlertLevel {
    /** 80% of the limit, to the owner. */
    WARNING,
    /** 100% of the limit, to the owner. */
    DUE,
    /** 8 business hours later, to the escalation contact. */
    ESCALATION
}
