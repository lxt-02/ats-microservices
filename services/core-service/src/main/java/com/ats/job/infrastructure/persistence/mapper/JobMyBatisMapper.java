package com.ats.job.infrastructure.persistence.mapper;

import com.ats.job.infrastructure.persistence.record.JobRecord;
import com.ats.job.infrastructure.persistence.view.JobSkillView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Mapper
public interface JobMyBatisMapper {

    int insert(JobRecord record);

    /** 0 rows when the version is outdated. */
    int update(JobRecord record);

    /** 0 rows when every opening is taken. */
    int reserveOpening(@Param("id") Long id);

    int releaseOpening(@Param("id") Long id);

    int fillOpening(@Param("id") Long id);

    Optional<JobRecord> findActiveById(@Param("id") Long id);

    List<JobRecord> findActiveByIds(@Param("ids") Collection<Long> ids);

    List<JobRecord> findPublishedWithDeadlineOnOrBefore(@Param("date") LocalDate date);

    List<JobSkillView> findSkillLevelsByJobIds(@Param("jobIds") Collection<Long> jobIds);

    int deleteSkills(@Param("jobId") Long jobId);

    int insertSkills(@Param("jobId") Long jobId, @Param("skillIds") Collection<Long> skillIds,
                     @Param("preferred") Collection<Long> preferredSkillIds);
}
