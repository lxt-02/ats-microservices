package com.ats.candidate.application.event;

/** A CV of the candidate was parsed, or the profile was edited: skills or experience may be different. */
public record CandidateProfileChangedEvent(Long candidateId) {
}
