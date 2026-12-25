package com.ats.interview.infrastructure.persistence.record;

import com.ats.shared.persistence.AuditableRecord;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Row of table {@code interview_slots}. */
@Getter
@Setter
@NoArgsConstructor
public class InterviewSlotRecord extends AuditableRecord {

    private Long jobId;
    private String interviewRound;
    private String interviewerName;
    private String interviewerEmail;
    private Long interviewerUserId;
    private Long templateId;
    private Instant startsAt;
    private Instant endsAt;
    private String location;
    private String status;
    private Long interviewId;
}
