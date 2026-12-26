package com.ats.notification.infrastructure.persistence.repository;

import com.ats.notification.domain.repository.UserNotificationRepository;
import com.ats.notification.domain.valueobject.UserNotification;
import com.ats.notification.infrastructure.persistence.mapper.UserNotificationMyBatisMapper;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public class MyBatisUserNotificationRepository implements UserNotificationRepository {

    private final UserNotificationMyBatisMapper mapper;

    public MyBatisUserNotificationRepository(UserNotificationMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void save(UserNotification notification) {
        mapper.insert(notification);
    }

    @Override
    public List<UserNotification> find(Long userId, boolean unreadOnly, int offset, int limit) {
        return mapper.find(userId, unreadOnly, offset, limit);
    }

    @Override
    public long count(Long userId, boolean unreadOnly) {
        return mapper.count(userId, unreadOnly);
    }

    @Override
    public boolean existsUnread(Long userId, String type) {
        return mapper.existsUnread(userId, type);
    }

    @Override
    public boolean markRead(Long id, Long userId, Instant now) {
        return mapper.markRead(id, userId, now) == 1;
    }

    @Override
    public void markAllRead(Long userId, Instant now) {
        mapper.markAllRead(userId, now);
    }

    @Override
    public void deleteByApplications(List<Long> applicationIds) {
        if (!applicationIds.isEmpty()) {
            mapper.deleteByApplications(applicationIds);
        }
    }
}
