package com.ats.sla.infrastructure.persistence.repository;

import com.ats.sla.domain.enums.SlaRole;
import com.ats.sla.domain.enums.SlaStage;
import com.ats.sla.domain.repository.SlaSettingsRepository;
import com.ats.sla.domain.valueobject.SlaSettings;
import com.ats.sla.domain.valueobject.StageLimit;
import com.ats.sla.domain.valueobject.WorkingCalendar;
import com.ats.sla.domain.valueobject.WorkingPeriod;
import com.ats.sla.infrastructure.persistence.mapper.SlaMyBatisMapper;
import com.ats.sla.infrastructure.persistence.record.HolidayRecord;
import com.ats.sla.infrastructure.persistence.record.StageLimitRecord;
import com.ats.sla.infrastructure.persistence.record.WorkingTimeRecord;
import org.springframework.stereotype.Repository;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.stream.Collectors;

@Repository
public class MyBatisSlaSettingsRepository implements SlaSettingsRepository {

    private final SlaMyBatisMapper mapper;

    public MyBatisSlaSettingsRepository(SlaMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public SlaSettings load() {
        WorkingTimeRecord time = mapper.findWorkingTime();
        return new SlaSettings(
                mapper.findLimits().stream().map(record -> new StageLimit(SlaStage.valueOf(record.getStage()),
                        record.getLimitHours(), record.isEnabled(),
                        SlaRole.valueOf(record.getEscalationContact()))).toList(),
                new WorkingCalendar(
                        Arrays.stream(time.getWorkingDays().split(","))
                                .map(day -> DayOfWeek.of(Integer.parseInt(day))).collect(Collectors.toSet()),
                        Arrays.stream(time.getWorkingHours().split(","))
                                .map(MyBatisSlaSettingsRepository::toPeriod).toList(),
                        mapper.findHolidays().stream()
                                .collect(Collectors.toMap(HolidayRecord::getHoliday, HolidayRecord::getHolidayName))));
    }

    @Override
    public void save(SlaSettings settings, String actor, Instant now) {
        mapper.lockWorkingTime();
        SlaSettings old = load();
        for (StageLimit limit : settings.stages()) {
            StageLimitRecord record = new StageLimitRecord();
            record.setStage(limit.stage().name());
            record.setLimitHours(limit.limitHours());
            record.setEnabled(limit.enabled());
            record.setEscalationContact(limit.escalationContact().name());
            mapper.updateLimit(record);
        }
        WorkingCalendar calendar = settings.calendar();
        mapper.updateWorkingTime(
                calendar.days().stream().map(day -> String.valueOf(day.getValue())).collect(Collectors.joining(",")),
                calendar.periods().stream().map(period -> period.start() + "-" + period.end())
                        .collect(Collectors.joining(",")));
        mapper.deleteHolidays();
        calendar.holidays().forEach(mapper::insertHoliday);
        mapper.insertSettingsChange(old.toString(), settings.toString(), actor, now);
    }

    private static WorkingPeriod toPeriod(String text) {
        String[] times = text.split("-");
        return new WorkingPeriod(LocalTime.parse(times[0]), LocalTime.parse(times[1]));
    }
}
