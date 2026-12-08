package com.ats.interview.application.command;

import java.time.Instant;

public record RescheduleInterviewCommand(Long interviewId, Instant scheduledAt, int durationMinutes,
                                         String location) {
}
