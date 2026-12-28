package com.ats.job.application.response;

/** A subscription as its link shows it. {@code active} is false until it is confirmed. */
public record JobAlertResponse(String email, String keyword, String departmentName, String location,
                               boolean active) {
}
