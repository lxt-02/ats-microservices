package com.ats.interview.application.service;

import com.ats.interview.domain.exception.InterviewRuleViolation;

import java.util.Locale;

/** Checks an uploaded Interview Notes file before reading it: .xlsx, not empty, at most 5 MB, ZIP signature. */
public final class SpreadsheetFiles {

    public static final long MAX_BYTES = 5L * 1024 * 1024;

    private SpreadsheetFiles() {
    }

    public static void check(String fileName, byte[] content) {
        if (fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw InterviewRuleViolation.invalidSpreadsheet("Invalid format. Only Excel (.xlsx) files are supported.");
        }
        if (content == null || content.length == 0) {
            throw InterviewRuleViolation.invalidSpreadsheet("The file is empty.");
        }
        if (content.length > MAX_BYTES) {
            throw InterviewRuleViolation.invalidSpreadsheet("File size exceeds the 5MB limit.");
        }
        if (content.length < 4 || content[0] != 'P' || content[1] != 'K') {
            throw InterviewRuleViolation.invalidSpreadsheet("The file is not a valid Excel (.xlsx) workbook.");
        }
    }

    /** File name safe to store and send back (no path, at most 255 characters). */
    public static String safeName(String fileName) {
        String name = fileName == null ? "file.xlsx" : fileName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\r\\n\"]", "_");
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }
}
