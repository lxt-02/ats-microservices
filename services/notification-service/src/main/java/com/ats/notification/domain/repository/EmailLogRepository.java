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

    /** True when an email of this type for the application was sent or is still being sent. */
    boolean existsActive(EmailType type, Long applicationId);
}
