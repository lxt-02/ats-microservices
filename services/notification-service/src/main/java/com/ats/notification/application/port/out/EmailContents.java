package com.ats.notification.application.port.out;

import com.ats.interview.application.contract.BookingEmail;
import com.ats.job.application.contract.JobAlertEmail;
import com.ats.matching.application.contract.JobInvitationEmail;
import com.ats.offer.application.contract.OfferEmail;
import com.ats.privacy.application.contract.ErasureOrder;
import com.ats.privacy.application.contract.PrivacyAnswerEmail;
import com.ats.privacy.application.contract.PrivacyLinkEmail;
import com.ats.sla.application.contract.SlaAlertEmail;

import java.util.List;
import java.util.Optional;

/**
 * What core-service adds to an event at the moment an email is prepared: names, salaries and new one-time links, which
 * events never carry. Empty when the record has moved on and there is nothing to send any more.
 */
public interface EmailContents {

    Optional<OfferEmail> offer(Long offerId);

    Optional<OfferEmail> offerApproval(Long offerId, Long approvalId);

    Optional<BookingEmail> booking(Long invitationId);

    Optional<SlaAlertEmail> slaAlert(Long alertId);

    Optional<PrivacyLinkEmail> privacyLink(Long linkId);

    Optional<PrivacyAnswerEmail> privacyAnswer(Long requestId);

    /** core-service forgets the address of the candidate (SRS 3.11.2). */
    void privacyAnswerSent(Long requestId);

    Optional<JobInvitationEmail> jobInvitation(Long invitationId);

    /** Without jobs: the email that asks to confirm the subscription. */
    Optional<JobAlertEmail> jobAlert(Long alertId, List<Long> jobIds);

    Optional<ErasureOrder> erasure(Long requestId);
}
