package com.ats.sla.domain.enums;

/** Who is responsible for a stage, or is told when it takes too long. */
public enum SlaRole {
    RECRUITER,
    HIRING_MANAGER,
    /** Has no account: the address of the offer approval policy (UC-04.7), email only. */
    HR_DIRECTOR
}
