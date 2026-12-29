package com.ats.integration.core;

import com.ats.interview.application.contract.BookingEmail;
import com.ats.job.application.contract.JobAlertEmail;
import com.ats.matching.application.contract.JobInvitationEmail;
import com.ats.notification.application.port.out.EmailContents;
import com.ats.offer.application.contract.OfferEmail;
import com.ats.privacy.application.contract.ErasureOrder;
import com.ats.privacy.application.contract.PrivacyAnswerEmail;
import com.ats.privacy.application.contract.PrivacyLinkEmail;
import com.ats.shared.exception.ConflictException;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.sla.application.contract.SlaAlertEmail;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** 404 and 409 mean that the record has moved on since the event. */
@Component
class HttpEmailContents implements EmailContents {

    private final CoreApi core;

    HttpEmailContents(CoreApi core) {
        this.core = core;
    }

    @Override
    public Optional<OfferEmail> offer(Long offerId) {
        return current(() -> core.offerEmail(offerId));
    }

    @Override
    public Optional<OfferEmail> offerApproval(Long offerId, Long approvalId) {
        return current(() -> core.offerApprovalEmail(offerId, approvalId));
    }

    @Override
    public Optional<BookingEmail> booking(Long invitationId) {
        return current(() -> core.bookingEmail(invitationId));
    }

    @Override
    public Optional<SlaAlertEmail> slaAlert(Long alertId) {
        return current(() -> core.slaAlertEmail(alertId));
    }

    @Override
    public Optional<PrivacyLinkEmail> privacyLink(Long linkId) {
        return current(() -> core.privacyLinkEmail(linkId));
    }

    @Override
    public Optional<PrivacyAnswerEmail> privacyAnswer(Long requestId) {
        return current(() -> core.privacyAnswerEmail(requestId));
    }

    @Override
    public void privacyAnswerSent(Long requestId) {
        core.privacyAnswerSent(requestId);
    }

    @Override
    public Optional<JobInvitationEmail> jobInvitation(Long invitationId) {
        return current(() -> core.jobInvitationEmail(invitationId));
    }

    @Override
    public Optional<JobAlertEmail> jobAlert(Long alertId, List<Long> jobIds) {
        return current(() -> core.jobAlertEmail(alertId, jobIds));
    }

    @Override
    public Optional<ErasureOrder> erasure(Long requestId) {
        return current(() -> core.findErasureOrder(requestId));
    }

    private static <T> Optional<T> current(Supplier<T> call) {
        try {
            return Optional.ofNullable(call.get());
        } catch (ResourceNotFoundException | ConflictException ex) {
            return Optional.empty();
        }
    }
}
