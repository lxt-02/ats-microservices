package com.ats.interview.application.port.out;

import java.util.Map;

/**
 * Reads an .xlsx Interview Notes file as template field → cell text (see InterviewNotesFormat). Date cells are
 * returned as yyyy-MM-dd, numbers without exponent.
 *
 * @throws com.ats.shared.exception.RuleViolationException when the file is not a readable .xlsx workbook
 */
public interface SpreadsheetReader {

    Map<String, String> readFields(byte[] xlsx);
}
