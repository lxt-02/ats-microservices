package com.ats.offer.application.usecase;

import com.ats.offer.application.event.OfferApprovalRequestedEvent;
import com.ats.offer.application.service.OfferClosing;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.aggregate.OfferApproval;
import com.ats.offer.domain.repository.OfferRepository;
import com.ats.shared.infrastructure.time.ClockConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.function.Consumer;

/**
 * What happens without a user: offers expire (BRULE-19) and a slow approver gets one reminder (UC-03.8). Every offer
 * has its own transaction and is checked again once it is locked, so an answer given meanwhile wins and one failure
 * does not stop the others.
 */
@Service
public class FollowUpOffersUseCase {

    private static final Logger log = LoggerFactory.getLogger(FollowUpOffersUseCase.class);
    private static final String SYSTEM = "system";
    private static final int BATCH = 200;
    private static final int REMIND_AFTER_BUSINESS_DAYS = 2;

    private final OfferRepository offerRepository;
    private final OfferClosing closing;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public FollowUpOffersUseCase(OfferRepository offerRepository, OfferClosing closing,
                                 ApplicationEventPublisher events, PlatformTransactionManager transactions,
                                 Clock clock) {
        this.offerRepository = offerRepository;
        this.closing = closing;
        this.events = events;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    /** The application stays OFFERED: the recruiter revises the offer or records the refusal. */
    public void expireOffers() {
        forEach("expire", offerRepository.findExpiredIds(clock.instant(), BATCH), offer -> {
            if (offer.expire(SYSTEM, clock.instant())) {
                closing.save(offer);
            }
        });
    }

    public void remindApprovers() {
        Instant askedBefore = businessDaysBefore(clock.instant(), REMIND_AFTER_BUSINESS_DAYS);
        forEach("remind the approver of", offerRepository.findIdsToRemind(askedBefore, BATCH), offer -> {
            OfferApproval step = offer.currentApproval().orElse(null);
            if (step == null || step.getRemindedAt() != null || step.getRequestedAt().isAfter(askedBefore)) {
                return;
            }
            offer.markReminded(clock.instant());
            offerRepository.save(offer);
            events.publishEvent(new OfferApprovalRequestedEvent(offer.getId(), offer.getApplicationId(),
                    offer.getJobId(), step.getId(), true));
        });
    }

    /** Monday to Friday, Vietnam time. */
    static Instant businessDaysBefore(Instant now, int days) {
        ZonedDateTime time = now.atZone(ClockConfiguration.BUSINESS_ZONE);
        for (int left = days; left > 0; ) {
            time = time.minusDays(1);
            if (time.getDayOfWeek() != DayOfWeek.SATURDAY && time.getDayOfWeek() != DayOfWeek.SUNDAY) {
                left--;
            }
        }
        return time.toInstant();
    }

    private void forEach(String what, List<Long> offerIds, Consumer<Offer> action) {
        for (Long id : offerIds) {
            try {
                transaction.executeWithoutResult(status -> offerRepository.lockById(id).ifPresent(action));
            } catch (RuntimeException ex) {
                log.error("Could not {} offer {}", what, id, ex);
            }
        }
    }
}
