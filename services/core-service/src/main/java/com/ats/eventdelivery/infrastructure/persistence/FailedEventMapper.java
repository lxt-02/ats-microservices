package com.ats.eventdelivery.infrastructure.persistence;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

@Mapper
public interface FailedEventMapper {

    /** 0 when the event is not in the list yet. A dismissed event that fails again is shown again. */
    int addFailure(FailedEventRecord record);

    int insert(FailedEventRecord record);

    List<FailedEventRecord> findFailed(@Param("limit") int limit, @Param("offset") int offset);

    long countFailed();

    /** Locked for this transaction; null when it is not in the list any more. */
    FailedEventRecord lockFailed(@Param("id") Long id);

    int markHandled(@Param("id") Long id, @Param("status") String status, @Param("actor") String actor,
                    @Param("now") Instant now, @Param("reason") String reason);
}
