package com.ats.notification.domain.repository;

import com.ats.notification.domain.aggregate.EmailLog;
import com.ats.notification.domain.enums.EmailType;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EmailLogRepository {

    EmailLog save(EmailLog log);

    Optional<EmailLog> findById(Long id);

    /** Pending emails whose next attempt is due, oldest first. */
    List<EmailLog> findDue(Instant now, int limit);

    /**
     * Reserves a due email until {@code until}. False when somebody else is sending it, it was sent or cancelled: every
     * email is claimed before it is sent, so two instances never send the same one.
     */
    boolean claim(Long id, Instant now, Instant until);

    /** Sent emails of this type whose recipient and content are still stored. */
    List<EmailLog> findSentWithContent(EmailType type, int limit);

    void removeContent(Long id);

    /**
     * BRULE-28: removes recipient, subject and content of all emails about these applications, and of others to this
     * address; pending ones are cancelled. Type, time and status stay (BRULE-07).
     */
    void erase(List<Long> applicationIds, String email);

    /** True when an email of this type for the application was sent or is still being sent. */
    boolean existsActive(EmailType type, Long applicationId);
}
