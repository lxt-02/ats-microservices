package com.ats.privacy.application.usecase;

import com.ats.candidate.application.contract.CandidateLifecycle;
import com.ats.privacy.application.contract.ErasureOrder;
import com.ats.privacy.application.contract.PrivacyAnswerEmail;
import com.ats.privacy.application.event.PrivacyRequestFinishedEvent;
import com.ats.privacy.application.response.PrivacyRequestResponse;
import com.ats.privacy.application.service.Erasures;
import com.ats.privacy.domain.aggregate.PrivacyRequest;
import com.ats.privacy.domain.enums.RequestStatus;
import com.ats.privacy.domain.repository.PrivacyRequestRepository;
import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.web.PageResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;

/** UC-04.9: the requests as an admin sees them, and what the other services need to know about them. */
@Service
public class ManagePrivacyRequestsUseCase {

    private static final String REMOVED = "Your personal data has been removed from our recruitment system.";

    private final PrivacyRequestRepository requestRepository;
    private final CandidateLifecycle candidates;
    private final Erasures erasures;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ManagePrivacyRequestsUseCase(PrivacyRequestRepository requestRepository, CandidateLifecycle candidates,
                                        Erasures erasures, ApplicationEventPublisher events, Clock clock) {
        this.requestRepository = requestRepository;
        this.candidates = candidates;
        this.erasures = erasures;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<PrivacyRequestResponse> list(boolean all, int page, int size) {
        return PageResponse.of(requestRepository.find(all, (page - 1) * size, size).stream()
                .map(PrivacyRequestResponse::of).toList(), page, size, requestRepository.count(all));
    }

    public PrivacyRequestResponse retry(Long id) {
        PrivacyRequest request = load(id);
        request.ensureInProgress("retry");
        erasures.repeat(request);
        return PrivacyRequestResponse.of(load(id));
    }

    @Transactional
    public PrivacyRequestResponse close(Long id, String actor) {
        PrivacyRequest request = lock(id);
        request.close(actor, clock.instant());
        return PrivacyRequestResponse.of(requestRepository.save(request));
    }

    @Transactional
    public PrivacyRequestResponse refuse(Long id, String reason, String actor) {
        PrivacyRequest request = lock(id);
        request.refuse(reason, actor, clock.instant());
        PrivacyRequest saved = requestRepository.save(request);
        events.publishEvent(new PrivacyRequestFinishedEvent(id, saved.getStatus().name()));
        return PrivacyRequestResponse.of(saved);
    }

    @Transactional(readOnly = true)
    public ErasureOrder order(Long id) {
        PrivacyRequest request = load(id);
        request.ensureInProgress("erase");
        return new ErasureOrder(id, request.getEmail(), request.getCandidateIds(), request.getCandidateIds().stream()
                .flatMap(candidateId -> candidates.findApplicationIds(candidateId).stream()).toList());
    }

    /** Empty when there is no email to send, or it has been sent. */
    @Transactional(readOnly = true)
    public Optional<PrivacyAnswerEmail> lastEmail(Long id) {
        PrivacyRequest request = load(id);
        if (request.getFinishedAt() == null || request.getEmail() == null) {
            return Optional.empty();
        }
        return Optional.of(new PrivacyAnswerEmail(id, request.getEmail(), request.getStatus().name(),
                request.getStatus() == RequestStatus.REFUSED ? request.getRefusalReason() : REMOVED));
    }

    @Transactional
    public void lastEmailSent(Long id) {
        PrivacyRequest request = lock(id);
        request.lastEmailSent();
        requestRepository.save(request);
    }

    private PrivacyRequest load(Long id) {
        return requestRepository.findById(id).orElseThrow(() -> notFound(id));
    }

    private PrivacyRequest lock(Long id) {
        return requestRepository.lockById(id).orElseThrow(() -> notFound(id));
    }

    private static ResourceNotFoundException notFound(Long id) {
        return new ResourceNotFoundException("Privacy request not found: " + id);
    }
}
