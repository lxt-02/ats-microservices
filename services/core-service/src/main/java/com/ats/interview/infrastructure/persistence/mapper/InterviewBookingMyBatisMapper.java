package com.ats.interview.infrastructure.persistence.mapper;

import com.ats.interview.infrastructure.persistence.record.BookingInvitationRecord;
import com.ats.interview.infrastructure.persistence.record.InterviewSlotRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;
import java.util.List;

/** Tables {@code interview_slots}, {@code booking_invitations} and {@code booking_links}. */
@Mapper
public interface InterviewBookingMyBatisMapper {

    int insertSlot(InterviewSlotRecord record);

    InterviewSlotRecord findSlot(@Param("id") Long id);

    List<InterviewSlotRecord> findSlots(@Param("jobId") Long jobId, @Param("round") String round,
                                        @Param("status") String status, @Param("from") Instant from);

    /** Only while the slot is OPEN. */
    int changeOpenSlot(@Param("id") Long id, @Param("status") String status, @Param("actor") String actor,
                       @Param("now") Instant now);

    int assignInterview(@Param("id") Long id, @Param("interviewId") Long interviewId);

    int releaseSlots(@Param("interviewId") Long interviewId, @Param("actor") String actor, @Param("now") Instant now);

    int cancelSlots(@Param("interviewId") Long interviewId, @Param("actor") String actor, @Param("now") Instant now);

    int insertInvitation(BookingInvitationRecord record);

    int updateInvitation(BookingInvitationRecord record);

    BookingInvitationRecord lockInvitation(@Param("id") Long id);

    List<BookingInvitationRecord> findInvitations(@Param("jobId") Long jobId, @Param("round") String round);

    int revokeUnused(@Param("applicationId") Long applicationId, @Param("round") String round);

    int insertLink(@Param("hash") String hash, @Param("invitationId") Long invitationId, @Param("now") Instant now);

    BookingInvitationRecord findByLink(@Param("hash") String hash);
}
