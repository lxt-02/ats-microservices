package com.ats.privacy.application.contract;

import java.time.Instant;
import java.util.Collection;
import java.util.Set;

/** BRULE-26. */
public interface PrivacyConsents {

    /**
     * Refused when the person has not agreed, or has seen another version of the notice than the current one
     * ({@code noticeVersion} may be null).
     */
    void ensureAgreed(boolean agreed, String noticeVersion);

    /** Stores the agreement to the current notice and, when given, to the talent pool. */
    void record(Long candidateId, boolean talentPool, String givenBy, Instant now);

    /** Those who agreed to be contacted about other jobs, have not withdrawn it, and whose period has not ended. */
    Set<Long> findInTalentPool(Collection<Long> candidateIds);
}
