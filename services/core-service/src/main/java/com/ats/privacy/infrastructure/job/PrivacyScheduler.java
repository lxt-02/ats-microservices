package com.ats.privacy.infrastructure.job;

import com.ats.privacy.application.usecase.ApplyRetentionUseCase;
import com.ats.privacy.application.usecase.FollowUpErasuresUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PrivacyScheduler {

    private final ApplyRetentionUseCase retention;
    private final FollowUpErasuresUseCase followUp;

    public PrivacyScheduler(ApplyRetentionUseCase retention, FollowUpErasuresUseCase followUp) {
        this.retention = retention;
        this.followUp = followUp;
    }

    @Scheduled(cron = "${ats.privacy.retention-cron:0 0 2 * * *}", zone = "Asia/Ho_Chi_Minh")
    public void applyRetention() {
        retention.execute();
    }

    @Scheduled(cron = "${ats.privacy.follow-up-cron:0 20 * * * *}")
    public void followUp() {
        followUp.execute();
    }
}
