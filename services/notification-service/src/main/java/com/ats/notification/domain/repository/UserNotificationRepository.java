package com.ats.notification.domain.repository;

import com.ats.notification.domain.valueobject.UserNotification;

import java.time.Instant;
import java.util.List;

/** In-app notifications of internal users (entity 17). */
public interface UserNotificationRepository {

    void save(UserNotification notification);

    /** The latest first. */
    List<UserNotification> find(Long userId, boolean unreadOnly, int offset, int limit);

    long count(Long userId, boolean unreadOnly);

    boolean existsUnread(Long userId, String type);

    /** False when the user has no such notification. */
    boolean markRead(Long id, Long userId, Instant now);

    void markAllRead(Long userId, Instant now);

    /** They name the candidate. */
    void deleteByApplications(List<Long> applicationIds);
}
