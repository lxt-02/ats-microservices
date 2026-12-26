package com.ats.notification.infrastructure.persistence.mapper;

import com.ats.notification.domain.valueobject.UserNotification;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

@Mapper
public interface UserNotificationMyBatisMapper {

    int insert(UserNotification notification);

    List<UserNotification> find(@Param("userId") Long userId, @Param("unreadOnly") boolean unreadOnly,
                                @Param("offset") int offset, @Param("limit") int limit);

    long count(@Param("userId") Long userId, @Param("unreadOnly") boolean unreadOnly);

    boolean existsUnread(@Param("userId") Long userId, @Param("type") String type);

    int markRead(@Param("id") Long id, @Param("userId") Long userId, @Param("now") Instant now);

    int markAllRead(@Param("userId") Long userId, @Param("now") Instant now);

    int deleteByApplications(@Param("applicationIds") List<Long> applicationIds);
}
