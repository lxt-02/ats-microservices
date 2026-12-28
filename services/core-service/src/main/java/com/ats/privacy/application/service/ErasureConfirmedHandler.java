package com.ats.privacy.application.service;

import com.ats.privacy.application.event.CandidateErasureConfirmedEvent;
import com.ats.privacy.domain.enums.ErasureService;
import com.ats.shared.messaging.EventHandler;
import com.ats.shared.messaging.EventMessage;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.Set;

/** Another service has erased its part of a candidate's data. Confirming twice does no harm. */
@Component
public class ErasureConfirmedHandler implements EventHandler {

    private final Erasures erasures;
    private final ObjectMapper json;

    public ErasureConfirmedHandler(Erasures erasures, ObjectMapper json) {
        this.erasures = erasures;
        this.json = json;
    }

    @Override
    public Set<String> types() {
        return Set.of("CandidateErasureConfirmed");
    }

    @Override
    public Runnable prepare(EventMessage event) {
        CandidateErasureConfirmedEvent confirmed =
                json.treeToValue(event.data(), CandidateErasureConfirmedEvent.class);
        ErasureService service = ErasureService.valueOf(confirmed.service());
        if (service == ErasureService.CORE) {
            throw new IllegalArgumentException("core-service confirms its own part");
        }
        return () -> erasures.confirm(confirmed.requestId(), service);
    }
}
