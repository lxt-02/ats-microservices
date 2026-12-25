package com.ats.interview.application.command;

import com.ats.interview.domain.enums.InterviewRound;

import java.time.Instant;
import java.util.List;

/** The interviewer and the template are ignored for the HM round, where the hiring manager of the job interviews. */
public record PublishSlotsCommand(Long jobId, InterviewRound round, String interviewerName, String interviewerEmail,
                                  Long templateId, String location, int slotMinutes, List<Instant> startTimes) {
}
