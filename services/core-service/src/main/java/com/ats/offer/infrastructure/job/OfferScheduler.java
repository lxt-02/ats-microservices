package com.ats.offer.infrastructure.job;

import com.ats.offer.application.usecase.FollowUpOffersUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Expires offers every minute and reminds approvers every hour. */
@Component
public class OfferScheduler {

    private final FollowUpOffersUseCase followUp;

    public OfferScheduler(FollowUpOffersUseCase followUp) {
        this.followUp = followUp;
    }

    @Scheduled(cron = "${ats.offers.expiry-cron:0 * * * * *}")
    public void expire() {
        followUp.expireOffers();
    }

    @Scheduled(cron = "${ats.offers.reminder-cron:0 5 * * * *}")
    public void remind() {
        followUp.remindApprovers();
    }
}
