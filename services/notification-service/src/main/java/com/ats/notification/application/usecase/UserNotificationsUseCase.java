package com.ats.notification.application.usecase;

import com.ats.notification.application.response.UserNotificationResponse;
import com.ats.notification.domain.repository.UserNotificationRepository;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.web.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** The notifications of the signed-in user. */
@Service
public class UserNotificationsUseCase {

    private final UserNotificationRepository repository;
    private final Clock clock;

    public UserNotificationsUseCase(UserNotificationRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserNotificationResponse> list(CurrentUser user, boolean unreadOnly, int page, int size) {
        return PageResponse.of(repository.find(user.userId(), unreadOnly, (page - 1) * size, size).stream()
                        .map(UserNotificationResponse::of).toList(), page, size,
                repository.count(user.userId(), unreadOnly));
    }

    @Transactional(readOnly = true)
    public long countUnread(CurrentUser user) {
        return repository.count(user.userId(), true);
    }

    @Transactional
    public void markRead(Long id, CurrentUser user) {
        if (!repository.markRead(id, user.userId(), clock.instant())) {
            throw new ResourceNotFoundException("Notification not found: " + id);
        }
    }

    @Transactional
    public void markAllRead(CurrentUser user) {
        repository.markAllRead(user.userId(), clock.instant());
    }
}
