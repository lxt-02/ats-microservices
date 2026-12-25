package com.ats.interview.domain.repository;

import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.SlotStatus;
import com.ats.interview.domain.valueobject.InterviewSlot;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InterviewSlotRepository {

    void publish(List<InterviewSlot> slots, String actor, Instant now);

    Optional<InterviewSlot> findById(Long id);

    /** Ordered by start; {@code status} may be null. */
    List<InterviewSlot> find(Long jobId, InterviewRound round, SlotStatus status, Instant startingFrom);

    /** Takes the slot in one atomic update; false when it is not open any more. */
    boolean book(Long slotId, String actor, Instant now);

    void assignInterview(Long slotId, Long interviewId);

    /** Cancels an open slot; false when it is not open any more. */
    boolean cancelOpen(Long slotId, String actor, Instant now);

    /** The interview left its slot: other candidates can book the time again, unless it has passed. */
    void releaseByInterview(Long interviewId, String actor, Instant now);

    /** The interview left its slot and the time is not offered again. */
    void cancelByInterview(Long interviewId, String actor, Instant now);
}
