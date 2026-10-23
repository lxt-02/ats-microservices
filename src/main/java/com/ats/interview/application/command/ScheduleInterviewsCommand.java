package com.ats.interview.application.command;

import com.ats.interview.domain.enums.InterviewRound;

import java.time.Instant;
import java.util.List;

/**
 * UC-02.11 / UC-02.15, one or many candidates (batch interview). Round 2 needs the interviewer's name and email
 * and uses {@code templateId} (default: newest active template); Round 3 uses {@code hiringManagerId} (default:
 * the job's hiring manager).
 */
public record ScheduleInterviewsCommand(
        InterviewRound round,
        List<Item> items,
        int durationMinutes,
        String location,
        String interviewerName,
        String interviewerEmail,
        Long hiringManagerId,
        Long templateId
) {

    public record Item(Long applicationId, Instant scheduledAt) {
    }
}
