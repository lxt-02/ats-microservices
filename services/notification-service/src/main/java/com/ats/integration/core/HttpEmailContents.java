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
import com.ats.shared.web.InternalApiClient;
import com.ats.sla.application.contract.SlaAlertEmail;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** 404 and 409 mean that the record has moved on since the event. */
@Component
class HttpEmailContents implements EmailContents {

    private final InternalApiClient coreApi;

    HttpEmailContents(InternalApiClient coreApi) {
        this.coreApi = coreApi;
    }

    @Override
    public Optional<OfferEmail> offer(Long offerId) {
        return post(OfferEmail.class, "/internal/offers/{id}/candidate-email", offerId);
    }

    @Override
    public Optional<OfferEmail> offerApproval(Long offerId, Long approvalId) {
        return post(OfferEmail.class, "/internal/offers/{id}/approvals/{approvalId}/email", offerId, approvalId);
    }

    @Override
    public Optional<BookingEmail> booking(Long invitationId) {
        return post(BookingEmail.class, "/internal/interview-invitations/{id}/email", invitationId);
    }

    @Override
    public Optional<SlaAlertEmail> slaAlert(Long alertId) {
        return get(SlaAlertEmail.class, "/internal/sla-alerts/{id}/email", alertId);
    }

    @Override
    public Optional<PrivacyLinkEmail> privacyLink(Long linkId) {
        return post(PrivacyLinkEmail.class, "/internal/privacy-links/{id}/email", linkId);
    }

    @Override
    public Optional<PrivacyAnswerEmail> privacyAnswer(Long requestId) {
        return get(PrivacyAnswerEmail.class, "/internal/privacy-requests/{id}/last-email", requestId);
    }

    @Override
    public void privacyAnswerSent(Long requestId) {
        coreApi.post(null, Void.class, "/internal/privacy-requests/{id}/last-email/sent", requestId);
    }

    @Override
    public Optional<JobInvitationEmail> jobInvitation(Long invitationId) {
        return get(JobInvitationEmail.class, "/internal/job-invitations/{id}/email", invitationId);
    }

    @Override
    public Optional<JobAlertEmail> jobAlert(Long alertId, List<Long> jobIds) {
        return get(JobAlertEmail.class, "/internal/job-alerts/{id}/email?jobIds={jobIds}", alertId,
                jobIds.stream().map(String::valueOf).collect(Collectors.joining(",")));
    }

    @Override
    public Optional<ErasureOrder> erasure(Long requestId) {
        return get(ErasureOrder.class, "/internal/privacy-requests/{id}", requestId);
    }

    private <T> Optional<T> get(Class<T> type, String path, Object... ids) {
        return current(() -> coreApi.get(type, path, ids));
    }

    private <T> Optional<T> post(Class<T> type, String path, Object... ids) {
        return current(() -> coreApi.post(null, type, path, ids));
    }

    private static <T> Optional<T> current(Supplier<T> call) {
        try {
            return Optional.ofNullable(call.get());
        } catch (ResourceNotFoundException | ConflictException ex) {
            return Optional.empty();
        }
    }
}
