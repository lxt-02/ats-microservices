package com.ats.sla.infrastructure.persistence.repository;

import com.ats.sla.domain.aggregate.StageClock;
import com.ats.sla.domain.enums.AlertLevel;
import com.ats.sla.domain.enums.SlaRole;
import com.ats.sla.domain.enums.SlaStage;
import com.ats.sla.domain.repository.StageClockRepository;
import com.ats.sla.domain.valueobject.SlaAlert;
import com.ats.sla.infrastructure.persistence.mapper.SlaMyBatisMapper;
import com.ats.sla.infrastructure.persistence.record.SlaAlertRecord;
import com.ats.sla.infrastructure.persistence.record.StageClockRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;

@Repository
public class MyBatisStageClockRepository implements StageClockRepository {

    private final SlaMyBatisMapper mapper;

    public MyBatisStageClockRepository(SlaMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void save(StageClock clock) {
        StageClockRecord record = new StageClockRecord();
        record.setId(clock.id());
        record.setApplicationId(clock.applicationId());
        record.setJobId(clock.jobId());
        record.setStage(clock.stage().name());
        record.setLimitHours(clock.limitHours());
        record.setEscalationContact(clock.escalationContact().name());
        record.setEnteredAt(clock.enteredAt());
        record.setStartsAt(clock.startsAt());
        record.setWarnAt(clock.warnAt());
        record.setDueAt(clock.dueAt());
        record.setEscalateAt(clock.escalateAt());
        if (clock.id() == null) {
            mapper.insertClock(record);
        } else {
            mapper.updateClock(record);
        }
    }

    @Override
    public Optional<StageClock> findById(Long id) {
        return Optional.ofNullable(mapper.findClock(id)).map(MyBatisStageClockRepository::toClock);
    }

    @Override
    public Optional<StageClock> lockById(Long id) {
        return Optional.ofNullable(mapper.lockClock(id)).map(MyBatisStageClockRepository::toClock);
    }

    @Override
    public Optional<StageClock> lockRunning(Long applicationId) {
        return Optional.ofNullable(mapper.lockRunningClock(applicationId)).map(MyBatisStageClockRepository::toClock);
    }

    @Override
    public void stop(Long applicationId, Instant now) {
        mapper.stopClock(applicationId, now);
    }

    @Override
    public List<Long> findIdsToAlert(Instant now, int limit) {
        return mapper.findIdsToAlert(now, limit);
    }

    @Override
    public List<StageClock> findUrgent(Set<Long> jobIds, Instant now, int offset, int limit) {
        return mapper.findUrgent(jobIds, now, offset, limit).stream().map(MyBatisStageClockRepository::toClock)
                .toList();
    }

    @Override
    public long countUrgent(Set<Long> jobIds, Instant now) {
        return mapper.countUrgent(jobIds, now);
    }

    @Override
    public Set<AlertLevel> findRaisedLevels(Long clockId) {
        return mapper.findAlerts(List.of(clockId)).stream().map(record -> AlertLevel.valueOf(record.getAlertLevel()))
                .collect(Collectors.toSet());
    }

    @Override
    public Map<Long, AlertLevel> findHighestLevels(Collection<Long> clockIds) {
        return clockIds.isEmpty() ? Map.of() : mapper.findAlerts(clockIds).stream()
                .collect(Collectors.toMap(SlaAlertRecord::getClockId,
                        record -> AlertLevel.valueOf(record.getAlertLevel()),
                        BinaryOperator.maxBy(AlertLevel::compareTo)));
    }

    @Override
    public SlaAlert addAlert(SlaAlert alert) {
        SlaAlertRecord record = new SlaAlertRecord();
        record.setClockId(alert.clockId());
        record.setAlertLevel(alert.level().name());
        record.setRecipientRole(alert.recipientRole().name());
        record.setRecipientUserId(alert.recipientUserId());
        record.setRaisedAt(alert.raisedAt());
        mapper.insertAlert(record);
        return toAlert(record);
    }

    @Override
    public Optional<SlaAlert> findAlert(Long alertId) {
        return Optional.ofNullable(mapper.findAlert(alertId)).map(MyBatisStageClockRepository::toAlert);
    }

    @Override
    public List<SlaAlert> findActiveAlerts(Long userId, int limit) {
        return mapper.findActiveAlerts(userId, limit).stream().map(MyBatisStageClockRepository::toAlert).toList();
    }

    private static StageClock toClock(StageClockRecord record) {
        return new StageClock(record.getId(), record.getApplicationId(), record.getJobId(),
                SlaStage.valueOf(record.getStage()), record.getLimitHours(),
                SlaRole.valueOf(record.getEscalationContact()), record.getEnteredAt(), record.getStartsAt(),
                record.getWarnAt(), record.getDueAt(), record.getEscalateAt(), record.getStoppedAt());
    }

    private static SlaAlert toAlert(SlaAlertRecord record) {
        return new SlaAlert(record.getId(), record.getClockId(), AlertLevel.valueOf(record.getAlertLevel()),
                SlaRole.valueOf(record.getRecipientRole()), record.getRecipientUserId(), record.getRaisedAt());
    }
}
