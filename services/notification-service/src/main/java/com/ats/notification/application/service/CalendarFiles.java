package com.ats.notification.application.service;

import com.ats.interview.application.contract.InterviewInfo;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Calendar files (.ics, RFC 5545) of interviews. The UID stays the same and SEQUENCE grows, so that calendar apps
 * update or remove the entry they have (BRULE-22).
 */
@Component
public class CalendarFiles {

    private static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
            .withZone(ZoneOffset.UTC);
    private static final Instant SEQUENCE_START = Instant.parse("2026-01-01T00:00:00Z");
    private static final int MAX_LINE_BYTES = 75;

    private final NotificationSettings settings;
    private final Clock clock;

    public CalendarFiles(NotificationSettings settings, Clock clock) {
        this.settings = settings;
        this.clock = clock;
    }

    public static String contentType(InterviewInfo interview) {
        return "text/calendar; charset=UTF-8; method=" + method(interview);
    }

    public byte[] of(InterviewInfo interview, String jobTitle, String recipient) {
        Instant now = clock.instant();
        boolean cancelled = cancelled(interview);
        List<String> lines = new ArrayList<>(List.of("BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//ATS//Interviews//EN",
                "METHOD:" + method(interview), "BEGIN:VEVENT",
                "UID:interview-" + interview.id() + "@ats",
                "SEQUENCE:" + Duration.between(SEQUENCE_START, now).toSeconds(),
                "DTSTAMP:" + UTC.format(now),
                "DTSTART:" + UTC.format(interview.scheduledAt()),
                "DTEND:" + UTC.format(interview.scheduledAt().plus(Duration.ofMinutes(interview.durationMinutes()))),
                "SUMMARY:" + escape("Interview: " + jobTitle + " at " + settings.getCompanyName())));
        if (interview.location() != null) {
            lines.add("LOCATION:" + escape(interview.location()));
        }
        lines.addAll(List.of("ORGANIZER:mailto:" + settings.getFromAddress(),
                "ATTENDEE;ROLE=REQ-PARTICIPANT:mailto:" + recipient,
                "STATUS:" + (cancelled ? "CANCELLED" : "CONFIRMED"), "END:VEVENT", "END:VCALENDAR"));
        StringBuilder file = new StringBuilder();
        lines.forEach(line -> file.append(fold(line)).append("\r\n"));
        return file.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String method(InterviewInfo interview) {
        return cancelled(interview) ? "CANCEL" : "REQUEST";
    }

    private static boolean cancelled(InterviewInfo interview) {
        return "CANCELLED".equals(interview.status());
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replaceAll("\\R", "\\\\n");
    }

    /** Lines longer than 75 bytes continue on the next line after a space. */
    private static String fold(String line) {
        StringBuilder folded = new StringBuilder();
        int bytes = 0;
        for (int codePoint : line.codePoints().toArray()) {
            String character = Character.toString(codePoint);
            int size = character.getBytes(StandardCharsets.UTF_8).length;
            if (bytes + size > MAX_LINE_BYTES) {
                folded.append("\r\n ");
                bytes = 1;
            }
            folded.append(character);
            bytes += size;
        }
        return folded.toString();
    }
}
