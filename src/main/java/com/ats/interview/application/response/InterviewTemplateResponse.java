package com.ats.interview.application.response;

import java.time.Instant;

public record InterviewTemplateResponse(Long id, String name, String fileName, long sizeBytes, boolean active,
                                        Instant createdAt, Instant updatedAt) {
}
