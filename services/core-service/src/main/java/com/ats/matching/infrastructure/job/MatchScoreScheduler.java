package com.ats.matching.infrastructure.job;

import com.ats.matching.application.usecase.CalculateMatchScoresUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Picks up what a restart or an error has left behind. */
@Component
public class MatchScoreScheduler {

    private final CalculateMatchScoresUseCase calculate;

    public MatchScoreScheduler(CalculateMatchScoresUseCase calculate) {
        this.calculate = calculate;
    }

    @Scheduled(cron = "${ats.matching.score-cron:15 * * * * *}")
    public void calculate() {
        calculate.executeLeftBehind();
    }
}
