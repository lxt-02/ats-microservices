package com.ats.candidate.application.contract;

/** The CV file of an application (e.g. attached to the interviewer's invitation). */
public record CvFile(String fileName, String contentType, byte[] content) {
}
