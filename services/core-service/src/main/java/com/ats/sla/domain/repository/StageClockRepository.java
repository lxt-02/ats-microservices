package com.ats.sla.domain.repository;

import com.ats.sla.domain.aggregate.StageClock;
import com.ats.sla.domain.enums.AlertLevel;
import com.ats.sla.domain.valueobject.SlaAlert;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface StageClockRepository {

    void save(StageClock clock);

    Optional<StageClock> findById(Long id);

    /** The clock cannot change until the transaction ends. */
    Optional<StageClock> lockById(Long id);

    Optional<StageClock> lockRunning(Long applicationId);

    void stop(Long applicationId, Instant now);

    /** Running clocks with an alert that is due and has not been raised. */
    List<Long> findIdsToAlert(Instant now, int limit);

    /** Running clocks past their warning time, the earliest due time first; {@code jobIds} null means every job. */
    List<StageClock> findUrgent(Set<Long> jobIds, Instant now, int offset, int limit);

    long countUrgent(Set<Long> jobIds, Instant now);

    Set<AlertLevel> findRaisedLevels(Long clockId);

    /** The highest level raised per clock. */
    Map<Long, AlertLevel> findHighestLevels(Collection<Long> clockIds);

    SlaAlert addAlert(SlaAlert alert);

    Optional<SlaAlert> findAlert(Long alertId);

    /** Alerts to this user whose clock is still running, newest first. */
    List<SlaAlert> findActiveAlerts(Long userId, int limit);
}
