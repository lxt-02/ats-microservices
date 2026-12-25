package com.ats.interview.infrastructure.persistence.repository;

import com.ats.interview.domain.aggregate.BookingInvitation;
import com.ats.interview.domain.enums.InterviewRound;
import com.ats.interview.domain.repository.BookingInvitationRepository;
import com.ats.interview.infrastructure.persistence.mapper.InterviewBookingMyBatisMapper;
import com.ats.interview.infrastructure.persistence.record.BookingInvitationRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class MyBatisBookingInvitationRepository implements BookingInvitationRepository {

    private final InterviewBookingMyBatisMapper mapper;

    public MyBatisBookingInvitationRepository(InterviewBookingMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public BookingInvitation save(BookingInvitation invitation) {
        BookingInvitationRecord record = new BookingInvitationRecord();
        record.setId(invitation.getId());
        record.setApplicationId(invitation.getApplicationId());
        record.setJobId(invitation.getJobId());
        record.setInterviewRound(invitation.getRound().name());
        record.setExpiresAt(invitation.getExpiresAt());
        record.setInterviewId(invitation.getInterviewId());
        record.setRescheduleUsed(invitation.isRescheduleUsed());
        record.setRevoked(invitation.isRevoked());
        record.setUnsuitableAt(invitation.getUnsuitableAt());
        record.setCreatedAt(invitation.getCreatedAt());
        record.setCreatedBy(invitation.getCreatedBy());
        if (record.getId() == null) {
            mapper.insertInvitation(record);
        } else {
            mapper.updateInvitation(record);
        }
        return toDomain(record);
    }

    @Override
    public Optional<BookingInvitation> lockById(Long id) {
        return Optional.ofNullable(mapper.lockInvitation(id)).map(MyBatisBookingInvitationRepository::toDomain);
    }

    @Override
    public List<BookingInvitation> findByJob(Long jobId, InterviewRound round) {
        return mapper.findInvitations(jobId, round == null ? null : round.name()).stream()
                .map(MyBatisBookingInvitationRepository::toDomain).toList();
    }

    @Override
    public void revokeUnused(Long applicationId, InterviewRound round) {
        mapper.revokeUnused(applicationId, round.name());
    }

    @Override
    public void saveLink(String tokenHash, Long invitationId, Instant now) {
        mapper.insertLink(tokenHash, invitationId, now);
    }

    @Override
    public Optional<BookingInvitation> findByLink(String tokenHash) {
        return Optional.ofNullable(mapper.findByLink(tokenHash)).map(MyBatisBookingInvitationRepository::toDomain);
    }

    private static BookingInvitation toDomain(BookingInvitationRecord record) {
        return new BookingInvitation(record.getId(), record.getApplicationId(), record.getJobId(),
                InterviewRound.valueOf(record.getInterviewRound()), record.getExpiresAt(), record.getInterviewId(),
                record.isRescheduleUsed(), record.isRevoked(), record.getUnsuitableAt(), record.getCreatedAt(),
                record.getCreatedBy());
    }
}
