package com.ats.sla.domain.enums;

import java.util.Arrays;
import java.util.Optional;

/** The open pipeline stages, named like ApplicationStatus, with their owner (SRS 3.10.1). */
public enum SlaStage {
    NEW(SlaRole.RECRUITER, null),
    CV_SCREENING(SlaRole.RECRUITER, null),
    CV_PASSED(SlaRole.RECRUITER, null),
    TECHNICAL_INTERVIEW(SlaRole.RECRUITER, "TECHNICAL"),
    TECH_PASSED(SlaRole.RECRUITER, null),
    HM_INTERVIEW(SlaRole.HIRING_MANAGER, "HIRING_MANAGER"),
    OFFERED(SlaRole.RECRUITER, null);

    private final SlaRole owner;
    private final String interviewRound;

    SlaStage(SlaRole owner, String interviewRound) {
        this.owner = owner;
        this.interviewRound = interviewRound;
    }

    /** Empty for the final states, which have no clock. */
    public static Optional<SlaStage> of(String applicationStatus) {
        return Arrays.stream(values()).filter(stage -> stage.name().equals(applicationStatus)).findFirst();
    }

    public SlaRole owner() {
        return owner;
    }

    /** InterviewRound name when the clock starts at the end of an interview; null otherwise. */
    public String interviewRound() {
        return interviewRound;
    }
}
