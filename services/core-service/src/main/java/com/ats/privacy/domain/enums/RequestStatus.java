package com.ats.privacy.domain.enums;

public enum RequestStatus {
    /** Waiting for every service to confirm. */
    IN_PROGRESS,
    /** The candidate was hired: the employee record is handled outside the ATS. */
    WAITING_FOR_ADMIN,
    COMPLETED,
    /** Handled by an admin outside the ATS. */
    CLOSED,
    REFUSED
}
