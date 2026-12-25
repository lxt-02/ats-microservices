package com.ats.privacy.domain.enums;

public enum RequestType {
    EXPORT,
    ERASURE,
    /** The candidate no longer wants to be contacted about other jobs. */
    WITHDRAWAL,
    /** Erased by the nightly run (BRULE-27); nobody asked, so nobody gets an email. */
    RETENTION
}
