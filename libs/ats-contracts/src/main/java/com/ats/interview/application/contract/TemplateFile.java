package com.ats.interview.application.contract;

/** An Interview Notes template file, e.g. attached to the interviewer's invitation email. */
public record TemplateFile(String fileName, byte[] content) {

    public static final String CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
}
