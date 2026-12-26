package com.ats.notification.domain.valueobject;

import java.util.ArrayList;
import java.util.List;

/**
 * A file attached to an email, stored as a reference so a retry can load it again: the CV of an application or an
 * Interview Notes template or the calendar entry of an interview.
 */
public record AttachmentRef(Kind kind, Long id) {

    public enum Kind {
        CV,
        INTERVIEW_TEMPLATE,
        /** Calendar file (.ics) of an interview. */
        CALENDAR
    }

    /** "CV:12;INTERVIEW_TEMPLATE:3". */
    public static String format(List<AttachmentRef> refs) {
        if (refs == null || refs.isEmpty()) {
            return null;
        }
        return String.join(";", refs.stream().map(ref -> ref.kind().name() + ":" + ref.id()).toList());
    }

    public static List<AttachmentRef> parse(String value) {
        List<AttachmentRef> refs = new ArrayList<>();
        if (value == null || value.isBlank()) {
            return refs;
        }
        for (String part : value.split(";")) {
            String[] pieces = part.split(":", 2);
            refs.add(new AttachmentRef(Kind.valueOf(pieces[0]), Long.valueOf(pieces[1])));
        }
        return refs;
    }
}
