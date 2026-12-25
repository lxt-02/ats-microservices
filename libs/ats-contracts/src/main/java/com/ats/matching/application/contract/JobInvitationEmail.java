package com.ats.matching.application.contract;

/** The invitation to apply for a job. The candidate applies on the Career Site as usual. */
public record JobInvitationEmail(Long invitationId, String recipientEmail, String candidateName, Long jobId,
                                 String jobTitle) {
}
