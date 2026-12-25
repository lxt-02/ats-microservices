package com.ats.interview.domain.repository;

import com.ats.interview.domain.aggregate.BookingInvitation;
import com.ats.interview.domain.enums.InterviewRound;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BookingInvitationRepository {

    BookingInvitation save(BookingInvitation invitation);

    /** Nobody else can use the invitation until the transaction ends. */
    Optional<BookingInvitation> lockById(Long id);

    /** Not revoked, newest first; {@code round} may be null. */
    List<BookingInvitation> findByJob(Long jobId, InterviewRound round);

    /** Earlier invitations of the application for this round that were not used stop working. */
    void revokeUnused(Long applicationId, InterviewRound round);

    void saveLink(String tokenHash, Long invitationId, Instant now);

    Optional<BookingInvitation> findByLink(String tokenHash);
}
