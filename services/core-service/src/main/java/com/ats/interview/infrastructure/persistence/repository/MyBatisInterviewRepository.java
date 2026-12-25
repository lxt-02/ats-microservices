package com.ats.interview.infrastructure.persistence.repository;

import com.ats.interview.domain.aggregate.Interview;
import com.ats.interview.domain.enums.InterviewResult;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.enums.InterviewStatus;
import com.ats.interview.domain.repository.InterviewRepository;
import com.ats.interview.domain.valueobject.BusyPeriod;
import com.ats.interview.domain.valueobject.InterviewNotes;
import com.ats.interview.infrastructure.persistence.mapper.InterviewMyBatisMapper;
import com.ats.interview.infrastructure.persistence.record.InterviewRecord;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class MyBatisInterviewRepository implements InterviewRepository {

    private final InterviewMyBatisMapper mapper;

    public MyBatisInterviewRepository(InterviewMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Interview save(Interview interview) {
        InterviewRecord record = toRecord(interview);
        if (record.getId() == null) {
            mapper.insert(record);
        } else {
            mapper.update(record);
        }
        return toDomain(mapper.findActiveById(record.getId()));
    }

    @Override
    public Optional<Interview> findById(Long id) {
        return Optional.ofNullable(mapper.findActiveById(id)).map(MyBatisInterviewRepository::toDomain);
    }

    @Override
    public List<Interview> findByApplicationId(Long applicationId) {
        return mapper.findActiveByApplicationId(applicationId).stream().map(MyBatisInterviewRepository::toDomain)
                .toList();
    }

    @Override
    public Optional<Interview> findScheduled(Long applicationId, InterviewRound round) {
        return Optional.ofNullable(mapper.findScheduled(applicationId, round.name()))
                .map(MyBatisInterviewRepository::toDomain);
    }

    @Override
    public void lockInterviewer(String email) {
        mapper.insertInterviewer(email);
        mapper.lockInterviewer(email);
    }

    @Override
    public Optional<Interview> lockById(Long id) {
        return Optional.ofNullable(mapper.lockById(id)).map(MyBatisInterviewRepository::toDomain);
    }

    @Override
    public List<BusyPeriod> findBusy(String interviewerEmail, Instant start, Instant end) {
        return mapper.findBusy(interviewerEmail, start, end);
    }

    @Override
    public List<Long> findIdsToRemind(int hours, Instant now) {
        return mapper.findIdsToRemind(reminderStage(hours), now, now.plus(Duration.ofHours(hours)));
    }

    @Override
    public boolean claimReminder(Long id, int hours, Instant now) {
        return mapper.claimReminder(id, reminderStage(hours), now, now.plus(Duration.ofHours(hours))) == 1;
    }

    @Override
    public Instant findPlannedAt(Long id) {
        return mapper.findPlannedAt(id);
    }

    /** The later reminder has the higher number, see V012. */
    private static int reminderStage(int hours) {
        return hours == 2 ? 2 : 1;
    }

    static InterviewRecord toRecord(Interview interview) {
        InterviewRecord record = new InterviewRecord();
        record.setId(interview.getId());
        record.setApplicationId(interview.getApplicationId());
        record.setJobId(interview.getJobId());
        record.setCandidateId(interview.getCandidateId());
        record.setInterviewRound(interview.getRound().name());
        record.setStatus(interview.getStatus().name());
        record.setScheduledAt(interview.getScheduledAt());
        record.setDurationMinutes(interview.getDurationMinutes());
        record.setLocation(interview.getLocation());
        record.setInterviewerName(interview.getInterviewerName());
        record.setInterviewerEmail(interview.getInterviewerEmail());
        record.setInterviewerUserId(interview.getInterviewerUserId());
        record.setTemplateId(interview.getTemplateId());
        InterviewNotes notes = interview.getNotes();
        if (notes != null) {
            record.setNotesInterviewerName(notes.interviewerName());
            record.setInterviewDate(notes.interviewDate());
            record.setResult(notes.result() == null ? null : notes.result().name());
            record.setScore(notes.score());
            record.setComments(notes.comments());
        }
        record.setNotesFileKey(interview.getNotesFileKey());
        record.setNotesFileName(interview.getNotesFileName());
        record.setNotesImportedAt(interview.getNotesImportedAt());
        record.setCancelReason(interview.getCancelReason());
        record.setCreatedAt(interview.getCreatedAt());
        record.setCreatedBy(interview.getCreatedBy());
        record.setUpdatedAt(interview.getUpdatedAt());
        record.setUpdatedBy(interview.getUpdatedBy());
        return record;
    }

    static Interview toDomain(InterviewRecord record) {
        InterviewNotes notes = record.getResult() == null && record.getComments() == null ? null
                : new InterviewNotes(record.getNotesInterviewerName(), record.getInterviewDate(),
                record.getResult() == null ? null : InterviewResult.valueOf(record.getResult()), record.getScore(),
                record.getComments());
        return Interview.restore(record.getId(), record.getApplicationId(), record.getJobId(),
                record.getCandidateId(), InterviewRound.valueOf(record.getInterviewRound()),
                InterviewStatus.valueOf(record.getStatus()), record.getScheduledAt(),
                record.getDurationMinutes() == null ? 0 : record.getDurationMinutes(), record.getLocation(),
                record.getInterviewerName(), record.getInterviewerEmail(), record.getInterviewerUserId(),
                record.getTemplateId(), notes, record.getNotesFileKey(), record.getNotesFileName(),
                record.getNotesImportedAt(), record.getCancelReason(), record.getCreatedAt(), record.getCreatedBy(),
                record.getUpdatedAt(), record.getUpdatedBy());
    }
}
