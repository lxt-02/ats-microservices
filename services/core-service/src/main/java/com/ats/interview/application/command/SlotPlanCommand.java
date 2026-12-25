package com.ats.interview.application.command;

import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.service.SlotGenerator;

/** Times to preview. {@code interviewerEmail} is ignored for the HM round. */
public record SlotPlanCommand(Long jobId, InterviewRound round, String interviewerEmail, SlotGenerator times) {
}
