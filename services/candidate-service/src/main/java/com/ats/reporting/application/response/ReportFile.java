package com.ats.reporting.application.response;

public record ReportFile(String fileName, String contentType, byte[] content) {
}
