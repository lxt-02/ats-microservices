package com.ats.job.application.contract;

/** What other modules may do with job alert subscriptions. */
public interface JobAlerts {

    /** The person has asked to be forgotten (BRULE-28). */
    void forget(String email);
}
