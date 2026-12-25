package com.ats.sla.infrastructure.job;

import com.ats.sla.application.usecase.RaiseSlaAlertsUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SlaAlertScheduler {

    private final RaiseSlaAlertsUseCase raiseAlerts;

    public SlaAlertScheduler(RaiseSlaAlertsUseCase raiseAlerts) {
        this.raiseAlerts = raiseAlerts;
    }

    @Scheduled(cron = "${ats.sla.alert-cron:0 */5 * * * *}")
    public void raise() {
        raiseAlerts.execute();
    }
}
