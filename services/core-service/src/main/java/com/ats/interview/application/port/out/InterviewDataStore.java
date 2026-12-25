package com.ats.interview.application.port.out;

import java.time.Instant;
import java.util.Map;

/** The interview tables as the privacy module needs them. */
public interface InterviewDataStore {

    /** Comments and reasons; the keys of the imported files stay until they are deleted. */
    void anonymise(Long candidateId, Instant now);

    /** Interview id and file key. */
    Map<Long, String> findFiles(Long candidateId);

    void forgetFile(Long interviewId);
}
