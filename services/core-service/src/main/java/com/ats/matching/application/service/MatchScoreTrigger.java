package com.ats.matching.application.service;

import com.ats.matching.application.event.ScoresRequestedEvent;
import com.ats.matching.application.usecase.CalculateMatchScoresUseCase;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Calculates in the background once the change is committed. */
@Component
public class MatchScoreTrigger {

    private final CalculateMatchScoresUseCase calculate;

    public MatchScoreTrigger(CalculateMatchScoresUseCase calculate) {
        this.calculate = calculate;
    }

    @Async
    @TransactionalEventListener
    public void on(ScoresRequestedEvent event) {
        calculate.execute(event.requestId());
    }
}
