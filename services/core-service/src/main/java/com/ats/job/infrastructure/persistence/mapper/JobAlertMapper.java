package com.ats.job.infrastructure.persistence.mapper;

import com.ats.job.infrastructure.persistence.record.JobAlertRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

@Mapper
public interface JobAlertMapper {

    int insert(JobAlertRecord record);

    JobAlertRecord findById(@Param("id") Long id);

    List<JobAlertRecord> findByEmail(@Param("email") String email);

    /** Confirmed subscriptions after {@code id}, in the order of their ids. */
    List<JobAlertRecord> findConfirmed(@Param("id") Long id, @Param("limit") int limit);

    int confirm(@Param("id") Long id, @Param("now") Instant now);

    /** 0 when somebody else has checked it meanwhile. */
    int checked(@Param("id") Long id, @Param("before") Instant before, @Param("now") Instant now);

    int delete(@Param("id") Long id);

    int deleteByEmail(@Param("email") String email);

    int deleteUnconfirmed(@Param("createdBefore") Instant createdBefore);
}
