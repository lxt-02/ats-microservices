package com.ats.user.application.service;

import com.ats.integration.core.CoreApi;
import com.ats.privacy.application.contract.ErasureOrder;
import com.ats.privacy.application.event.CandidateErasureConfirmedEvent;
import com.ats.privacy.application.event.CandidateErasureRequestedEvent;
import com.ats.shared.exception.ConflictException;
import com.ats.shared.messaging.EventHandler;
import com.ats.shared.messaging.EventMessage;
import com.ats.shared.security.access.AccessGrantsCache;
import com.ats.shared.feign.Found;
import com.ats.user.domain.repository.UserRepository;
import com.ats.user.domain.valueobject.Email;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;
import java.util.Set;

/**
 * BRULE-28 in this service: the candidate's account, sessions and social login are deleted, then core-service is told.
 * Accounts of staff with the same address are kept.
 */
@Component
public class CandidateErasureHandler implements EventHandler {

    private static final String SERVICE = "IDENTITY";

    private final CoreApi coreApi;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher events;
    private final ObjectMapper json;
    private final AccessGrantsCache grants;

    public CandidateErasureHandler(CoreApi coreApi, UserRepository userRepository,
                                   ApplicationEventPublisher events, ObjectMapper json,
                                   AccessGrantsCache grants) {
        this.coreApi = coreApi;
        this.userRepository = userRepository;
        this.events = events;
        this.json = json;
        this.grants = grants;
    }

    @Override
    public Set<String> types() {
        return Set.of("CandidateErasureRequested");
    }

    @Override
    public Runnable prepare(EventMessage event) {
        CandidateErasureRequestedEvent request =
                json.treeToValue(event.data(), CandidateErasureRequestedEvent.class);
        Optional<ErasureOrder> order = request.pendingServices().contains(SERVICE) ? order(request.requestId())
                : Optional.empty();
        return () -> order.ifPresent(found -> {
            if (found.email() != null) {
                userRepository.eraseCandidates(Email.of(found.email())).forEach(grants::evict);
            }
            events.publishEvent(new CandidateErasureConfirmedEvent(request.requestId(), SERVICE));
        });
    }

    /** Empty when the request is not in progress any more. */
    private Optional<ErasureOrder> order(Long requestId) {
        try {
            return Found.in(() -> coreApi.findErasureOrder(requestId));
        } catch (ConflictException ex) {
            return Optional.empty();
        }
    }
}
