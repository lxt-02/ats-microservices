package com.ats.candidate.application.service;

import com.ats.candidate.application.event.CvUploadedEvent;
import com.ats.candidate.application.usecase.ParseCvUseCase;
import com.ats.shared.web.CorrelationId;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.bulkhead.ThreadPoolBulkhead;
import io.github.resilience4j.bulkhead.ThreadPoolBulkheadRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * UC-02.4: parses each uploaded CV in the background once the upload is committed. Parsing has its own few threads (a
 * bulkhead, {@code resilience4j.thread-pool-bulkhead.instances.cv-parsing}): however slow the CVs are, they cannot take
 * the threads of other background work, nor more database connections than there are parsing threads.
 */
@Component
public class CvParsingTrigger {

    private static final Logger log = LoggerFactory.getLogger(CvParsingTrigger.class);

    private final ParseCvUseCase parseCvUseCase;
    private final ThreadPoolBulkhead bulkhead;
    private final Set<Long> accepted = ConcurrentHashMap.newKeySet();

    public CvParsingTrigger(ParseCvUseCase parseCvUseCase, ThreadPoolBulkheadRegistry bulkheads) {
        this.parseCvUseCase = parseCvUseCase;
        this.bulkhead = bulkheads.bulkhead("cv-parsing");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCvUploaded(CvUploadedEvent event) {
        parseInBackground(event.cvId());
    }

    /** With a full queue the CV stays PENDING and is offered again later. */
    public void parseInBackground(Long cvId) {
        if (!accepted.add(cvId)) {
            return;
        }
        String correlationId = CorrelationId.currentOrNew();
        try {
            bulkhead.executeRunnable(() -> CorrelationId.run(correlationId, () -> {
                try {
                    parse(cvId);
                } finally {
                    accepted.remove(cvId);
                }
            }));
        } catch (BulkheadFullException ex) {
            accepted.remove(cvId);
            log.warn("Too many CVs are waiting to be parsed; CV {} is parsed later", cvId);
        }
    }

    /** Never throws: a CV that cannot be parsed is marked FAILED. */
    private void parse(Long cvId) {
        try {
            parseCvUseCase.execute(cvId);
        } catch (RuntimeException ex) {
            log.error("Parsing CV {} failed", cvId, ex);
            try {
                parseCvUseCase.markFailed(cvId);
            } catch (RuntimeException markFailed) {
                // Database down: the CV stays PENDING and is picked up later
                log.error("CV {} could not be marked as failed", cvId, markFailed);
            }
        }
    }
}
