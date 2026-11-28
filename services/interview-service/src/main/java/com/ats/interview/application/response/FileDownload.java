package com.ats.interview.application.response;

public record FileDownload(String fileName, String contentType, byte[] content) {
}
