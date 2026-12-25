package com.ats.interview.infrastructure.persistence.repository;

import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.SlotStatus;
import com.ats.interview.domain.repository.InterviewSlotRepository;
import com.ats.interview.domain.valueobject.InterviewSlot;
import com.ats.interview.domain.valueobject.Interviewer;
import com.ats.interview.infrastructure.persistence.mapper.InterviewBookingMyBatisMapper;
import com.ats.interview.infrastructure.persistence.record.InterviewSlotRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class MyBatisInterviewSlotRepository implements InterviewSlotRepository {

    private final InterviewBookingMyBatisMapper mapper;

    public MyBatisInterviewSlotRepository(InterviewBookingMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void publish(List<InterviewSlot> slots, String actor, Instant now) {
        for (InterviewSlot slot : slots) {
            InterviewSlotRecord record = new InterviewSlotRecord();
            record.setJobId(slot.jobId());
            record.setInterviewRound(slot.round().name());
            record.setInterviewerName(slot.interviewer().name());
            record.setInterviewerEmail(slot.interviewer().email());
            record.setInterviewerUserId(slot.interviewer().userId());
            record.setTemplateId(slot.templateId());
            record.setStartsAt(slot.startsAt());
            record.setEndsAt(slot.endsAt());
            record.setLocation(slot.location());
            record.setStatus(slot.status().name());
            record.setCreatedAt(now);
            record.setCreatedBy(actor);
            record.setUpdatedAt(now);
            record.setUpdatedBy(actor);
            mapper.insertSlot(record);
        }
    }

    @Override
    public Optional<InterviewSlot> findById(Long id) {
        return Optional.ofNullable(mapper.findSlot(id)).map(MyBatisInterviewSlotRepository::toDomain);
    }

    @Override
    public List<InterviewSlot> find(Long jobId, InterviewRound round, SlotStatus status, Instant startingFrom) {
        return mapper.findSlots(jobId, round == null ? null : round.name(), status == null ? null : status.name(),
                startingFrom).stream().map(MyBatisInterviewSlotRepository::toDomain).toList();
    }

    @Override
    public boolean book(Long slotId, String actor, Instant now) {
        return mapper.changeOpenSlot(slotId, SlotStatus.BOOKED.name(), actor, now) == 1;
    }

    @Override
    public void assignInterview(Long slotId, Long interviewId) {
        mapper.assignInterview(slotId, interviewId);
    }

    @Override
    public boolean cancelOpen(Long slotId, String actor, Instant now) {
        return mapper.changeOpenSlot(slotId, SlotStatus.CANCELLED.name(), actor, now) == 1;
    }

    @Override
    public void releaseByInterview(Long interviewId, String actor, Instant now) {
        mapper.releaseSlots(interviewId, actor, now);
    }

    @Override
    public void cancelByInterview(Long interviewId, String actor, Instant now) {
        mapper.cancelSlots(interviewId, actor, now);
    }

    private static InterviewSlot toDomain(InterviewSlotRecord record) {
        return new InterviewSlot(record.getId(), record.getJobId(),
                InterviewRound.valueOf(record.getInterviewRound()), new Interviewer(record.getInterviewerName(),
                record.getInterviewerEmail(), record.getInterviewerUserId()), record.getTemplateId(),
                record.getStartsAt(), record.getEndsAt(), record.getLocation(),
                SlotStatus.valueOf(record.getStatus()), record.getInterviewId());
    }
}
