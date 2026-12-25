package com.ats.sla.infrastructure.persistence.mapper;

import com.ats.sla.infrastructure.persistence.record.HolidayRecord;
import com.ats.sla.infrastructure.persistence.record.SlaAlertRecord;
import com.ats.sla.infrastructure.persistence.record.StageClockRecord;
import com.ats.sla.infrastructure.persistence.record.StageLimitRecord;
import com.ats.sla.infrastructure.persistence.record.WorkingTimeRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Mapper
public interface SlaMyBatisMapper {

    List<StageLimitRecord> findLimits();

    WorkingTimeRecord findWorkingTime();

    WorkingTimeRecord lockWorkingTime();

    List<HolidayRecord> findHolidays();

    int updateLimit(StageLimitRecord record);

    int updateWorkingTime(@Param("days") String days, @Param("hours") String hours);

    int deleteHolidays();

    int insertHoliday(@Param("day") LocalDate day, @Param("name") String name);

    int insertSettingsChange(@Param("oldValue") String oldValue, @Param("newValue") String newValue,
                             @Param("actor") String actor, @Param("now") Instant now);

    int insertClock(StageClockRecord record);

    int updateClock(StageClockRecord record);

    StageClockRecord findClock(@Param("id") Long id);

    StageClockRecord lockClock(@Param("id") Long id);

    StageClockRecord lockRunningClock(@Param("applicationId") Long applicationId);

    int stopClock(@Param("applicationId") Long applicationId, @Param("now") Instant now);

    List<Long> findIdsToAlert(@Param("now") Instant now, @Param("limit") int limit);

    List<StageClockRecord> findUrgent(@Param("jobIds") Collection<Long> jobIds, @Param("now") Instant now,
                                      @Param("offset") int offset, @Param("limit") int limit);

    long countUrgent(@Param("jobIds") Collection<Long> jobIds, @Param("now") Instant now);

    int insertAlert(SlaAlertRecord record);

    SlaAlertRecord findAlert(@Param("id") Long id);

    List<SlaAlertRecord> findAlerts(@Param("clockIds") Collection<Long> clockIds);

    List<SlaAlertRecord> findActiveAlerts(@Param("userId") Long userId, @Param("limit") int limit);
}
