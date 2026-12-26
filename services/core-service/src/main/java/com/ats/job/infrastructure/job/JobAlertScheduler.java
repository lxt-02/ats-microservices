package com.ats.job.infrastructure.job;

import com.ats.job.application.usecase.ManageJobAlertsUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class JobAlertScheduler {

    private final ManageJobAlertsUseCase useCase;

    JobAlertScheduler(ManageJobAlertsUseCase useCase) {
        this.useCase = useCase;
    }

    /** Hourly, so that jobs published together arrive in one email. */
    @Scheduled(cron = "${ats.job-alerts.cron:0 0 * * * *}")
    public void sendDue() {
        useCase.sendDue();
    }
}
