package com.ats.interview.domain.service;

import com.ats.interview.domain.enums.InterviewResult;
import com.ats.interview.domain.valueobject.InterviewNotes;
import com.ats.interview.domain.valueobject.NotesFieldError;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The company-standard Interview Notes template (BRULE-03): the labels it must contain and the validation of a
 * completed file. A spreadsheet is read as label → value pairs (see the infrastructure reader); labels are matched
 * ignoring case, spaces, punctuation and Vietnamese accents.
 */
public final class InterviewNotesFormat {

    public static final String INTERVIEWER_NAME = "Interviewer Name";
    public static final String INTERVIEW_DATE = "Interview Date";
    public static final String RESULT = "Result";
    public static final String SCORE = "Evaluation Score";
    public static final String COMMENTS = "Comments";
    /** Optional: when present it must match the interview's application. */
    public static final String APPLICATION_ID = "Application ID";

    public static final List<String> REQUIRED_FIELDS = List.of(INTERVIEWER_NAME, INTERVIEW_DATE, RESULT, SCORE,
            COMMENTS);

    private static final int MAX_NAME = 255;
    private static final int MAX_COMMENTS = 5000;
    private static final BigDecimal MIN_SCORE = BigDecimal.ONE;
    private static final BigDecimal MAX_SCORE = BigDecimal.TEN;

    private static final Map<String, String> ALIASES = new LinkedHashMap<>();

    static {
        alias(INTERVIEWER_NAME, "interviewer name", "interviewer", "nguoi phong van", "ten nguoi phong van");
        alias(INTERVIEW_DATE, "interview date", "date", "ngay phong van");
        alias(RESULT, "result", "pass/fail result", "pass/fail", "pass fail", "ket qua");
        alias(SCORE, "evaluation score", "score", "diem", "diem danh gia");
        alias(COMMENTS, "comments", "comment", "technical comments", "nhan xet");
        alias(APPLICATION_ID, "application id", "ma ung tuyen");
    }

    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("d/M/uuuu"), DateTimeFormatter.ofPattern("d-M-uuuu"),
            DateTimeFormatter.ofPattern("d.M.uuuu"));

    private InterviewNotesFormat() {
    }

    private static void alias(String field, String... names) {
        for (String name : names) {
            ALIASES.put(key(name), field);
        }
    }

    /** The template field a cell label stands for, if any. */
    public static Optional<String> fieldOf(String label) {
        return label == null ? Optional.empty() : Optional.ofNullable(ALIASES.get(key(label)));
    }

    /** Required labels missing from a template or a completed file. */
    public static List<String> missingFields(Map<String, String> values) {
        return REQUIRED_FIELDS.stream().filter(field -> !values.containsKey(field)).toList();
    }

    /**
     * Validates a completed file. {@code values} maps template fields to the raw cell text (dates as yyyy-MM-dd
     * when the cell is a date). Returns either the notes or every problem found.
     */
    public static Validation validate(Map<String, String> values, String expectedApplicationCode) {
        List<NotesFieldError> errors = new ArrayList<>();
        for (String field : missingFields(values)) {
            errors.add(new NotesFieldError(field, "Field \"" + field + "\" is missing from the file"));
        }
        if (!errors.isEmpty()) {
            return new Validation(null, errors);
        }

        String name = clean(values.get(INTERVIEWER_NAME));
        if (name == null) {
            errors.add(new NotesFieldError(INTERVIEWER_NAME, "Interviewer name is required"));
        } else if (name.length() > MAX_NAME) {
            errors.add(new NotesFieldError(INTERVIEWER_NAME, "Interviewer name is too long"));
        }

        LocalDate date = parseDate(clean(values.get(INTERVIEW_DATE)));
        if (date == null) {
            errors.add(new NotesFieldError(INTERVIEW_DATE, "Interview date must be a date (e.g. 2026-10-23 or 23/10/2026)"));
        }

        Optional<InterviewResult> result = InterviewResult.parse(clean(values.get(RESULT)));
        if (result.isEmpty()) {
            errors.add(new NotesFieldError(RESULT, "Result must be Pass or Fail"));
        }

        BigDecimal score = parseScore(clean(values.get(SCORE)));
        if (score == null) {
            errors.add(new NotesFieldError(SCORE, "Evaluation score must be a number from 1 to 10"));
        }

        String comments = clean(values.get(COMMENTS));
        if (comments == null) {
            errors.add(new NotesFieldError(COMMENTS, "Comments are required"));
        } else if (comments.length() > MAX_COMMENTS) {
            errors.add(new NotesFieldError(COMMENTS, "Comments must be at most " + MAX_COMMENTS + " characters"));
        }

        String applicationCode = clean(values.get(APPLICATION_ID));
        if (applicationCode != null && expectedApplicationCode != null
                && !applicationCode.equalsIgnoreCase(expectedApplicationCode)) {
            errors.add(new NotesFieldError(APPLICATION_ID, "The file is for application " + applicationCode
                    + ", not " + expectedApplicationCode));
        }

        if (!errors.isEmpty()) {
            return new Validation(null, errors);
        }
        return new Validation(new InterviewNotes(name, date, result.get(), score, comments), List.of());
    }

    public record Validation(InterviewNotes notes, List<NotesFieldError> errors) {

        public boolean valid() {
            return errors.isEmpty();
        }
    }

    private static LocalDate parseDate(String value) {
        if (value == null) {
            return null;
        }
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(value, format);
            } catch (DateTimeParseException ignored) {
                // next format
            }
        }
        return null;
    }

    private static BigDecimal parseScore(String value) {
        if (value == null) {
            return null;
        }
        try {
            BigDecimal score = new BigDecimal(value.replace(',', '.')).stripTrailingZeros();
            if (score.scale() > 1 || score.compareTo(MIN_SCORE) < 0 || score.compareTo(MAX_SCORE) > 0) {
                return null;
            }
            return score.scale() < 0 ? score.setScale(0) : score;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String key(String label) {
        String withoutHints = label.replaceAll("\\([^)]*\\)", " ");
        String plain = Normalizer.normalize(withoutHints, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT);
        return plain.replaceAll("[^a-z0-9/]+", " ").replaceAll("\\s*/\\s*", "/").trim().replaceAll(":$", "");
    }
}
