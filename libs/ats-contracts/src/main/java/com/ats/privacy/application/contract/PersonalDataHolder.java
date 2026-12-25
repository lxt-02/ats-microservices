package com.ats.privacy.application.contract;

import java.time.Instant;
import java.util.List;

/** Implemented by every module that keeps personal data of candidates. */
public interface PersonalDataHolder {

    /** The candidate's own data; internal assessments are left out. */
    PersonalData export(Subject subject);

    /**
     * Ends what is still open and removes everything SRS 3.11.2 lists, in the transaction of the caller. Dates, stages
     * and results stay for the reports. Files are deleted later by {@link #deleteFiles}, once this is committed.
     */
    void erase(Subject subject, Instant now);

    /** Deletes the files of an erased candidate. False when one is left; then it is tried again later. */
    boolean deleteFiles(Subject subject);

    record Subject(Long candidateId, List<Long> applicationIds) {
    }
}
