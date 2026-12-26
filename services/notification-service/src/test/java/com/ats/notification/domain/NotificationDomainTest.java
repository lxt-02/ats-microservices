package com.ats.notification.domain;

import com.ats.notification.domain.aggregate.EmailLog;
import com.ats.notification.domain.aggregate.EmailTemplate;
import com.ats.notification.domain.enums.EmailStatus;
import com.ats.notification.domain.enums.EmailType;
import com.ats.notification.domain.service.TemplateRenderer;
import com.ats.notification.domain.valueobject.AttachmentRef;
import com.ats.shared.exception.RuleViolationException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NotificationDomainTest {

    private static final Instant NOW = Instant.parse("2026-10-23T03:00:00Z");

    @Test
    void renderingEscapesValuesInBodiesOnly() {
        String template = "Hi {{ candidateName }}, {{jobTitle}} {{unknown}}";
        Map<String, String> values = Map.of("candidateName", "<b>An</b>", "jobTitle", "R&D");
        assertEquals("Hi &lt;b&gt;An&lt;/b&gt;, R&amp;D ", TemplateRenderer.render(template, values, true));
        assertEquals("Hi <b>An</b>, R&D ", TemplateRenderer.render(template, values, false));
        assertEquals(Set.of("candidateName", "jobTitle", "unknown"), TemplateRenderer.placeholders(template));
        assertEquals("Hello\nOpen (https://x.dev) now", TemplateRenderer.toPlainText(
                "<p>Hello</p><a href=\"https://x.dev\">Open</a> now"));
    }

    @Test
    void retriesAfterOneFiveAndFifteenMinutesThenFails() {
        EmailLog log = EmailLog.queue(EmailType.AUTO_REPLY, 1, "a@b.dev", "s", "b", 1L, null, List.of(), null, "x", NOW);
        log.markFailed("timeout", NOW);
        assertEquals(EmailStatus.PENDING, log.getStatus());
        assertEquals(NOW.plus(Duration.ofMinutes(1)), log.getNextAttemptAt());
        log.markFailed("timeout", NOW);
        assertEquals(NOW.plus(Duration.ofMinutes(5)), log.getNextAttemptAt());
        log.markFailed("timeout", NOW);
        assertEquals(NOW.plus(Duration.ofMinutes(15)), log.getNextAttemptAt());
        log.markFailed("timeout", NOW);
        assertEquals(EmailStatus.FAILED, log.getStatus());
        assertEquals(4, log.getAttempts());
        assertNull(log.getNextAttemptAt());

        EmailLog sensitive = EmailLog.queue(EmailType.HM_PROFILE_SHARE, 1, "hm@b.dev", "s", "b", 1L, null,
                List.of(), null, "x", NOW);
        sensitive.markFailed("timeout", NOW);
        assertEquals(EmailStatus.FAILED, sensitive.getStatus(), "one-time links are not retried");
    }

    @Test
    void templateUpdatesCheckVariablesAndBumpTheVersion() {
        EmailTemplate template = EmailTemplate.restore(1L, EmailType.REJECTION, "Rejection", "s", "b", 3, true, NOW,
                "system");
        RuleViolationException error = assertThrows(RuleViolationException.class, () -> template.update(null,
                "Sorry {{candidateName}}", "Salary {{salary}} {{trackUrl}}", true, "1", NOW));
        assertEquals("EMAIL_R1", error.getRule());
        assertEquals(Set.of("salary", "trackUrl"), error.getDetails().get("unknown"));

        template.update(null, "Sorry {{candidateName}}\r\n", "<p>{{jobTitle}} – {{stageName}}</p>", false, "1", NOW);
        assertEquals(4, template.getVersion());
        assertEquals("Sorry {{candidateName}}", template.getSubject());
    }

    @Test
    void attachmentReferences() {
        List<AttachmentRef> refs = List.of(new AttachmentRef(AttachmentRef.Kind.CV, 12L),
                new AttachmentRef(AttachmentRef.Kind.INTERVIEW_TEMPLATE, 3L));
        assertEquals("CV:12;INTERVIEW_TEMPLATE:3", AttachmentRef.format(refs));
        assertEquals(refs, AttachmentRef.parse("CV:12;INTERVIEW_TEMPLATE:3"));
    }
}
