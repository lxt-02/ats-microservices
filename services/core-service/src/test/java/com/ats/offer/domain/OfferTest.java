package com.ats.offer.domain;

import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.aggregate.OfferApproval;
import com.ats.offer.domain.aggregate.OfferPolicy;
import com.ats.offer.domain.enums.ApproverRole;
import com.ats.offer.domain.enums.OfferCurrency;
import com.ats.offer.domain.enums.OfferStatus;
import com.ats.offer.domain.service.ApprovalLevels;
import com.ats.offer.domain.valueobject.OfferTerms;
import com.ats.shared.exception.RuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OfferTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    /** 6 March 2027, 00:30 in Vietnam. */
    private static final Instant NOW = Instant.parse("2027-03-05T17:30:00Z");
    private static final LocalDate TODAY = LocalDate.of(2027, 3, 6);

    /** BRULE-17. */
    @Test
    void theHrDirectorApprovesWhatIsOverBudget() {
        OfferPolicy policy = new OfferPolicy("hr@example.com", 5, Map.of(OfferCurrency.VND, new BigDecimal("300")));
        assertEquals(1, levels("100", OfferCurrency.VND, "100", policy));
        assertEquals(2, levels("100.01", OfferCurrency.VND, "100", policy));
        assertEquals(2, levels("1", OfferCurrency.USD, "100", policy));
        assertEquals(1, levels("300", OfferCurrency.VND, null, policy));
        assertEquals(2, levels("301", OfferCurrency.VND, null, policy));
        assertEquals(2, levels("1", OfferCurrency.VND, null, new OfferPolicy(null, 5, Map.of())));
    }

    /** BRULE-19: until the end of the last day in Vietnam, not in UTC. */
    @Test
    void anOfferIsValidUntilTheEndOfTheLastDay() {
        Offer offer = sent(3);
        assertEquals(Instant.parse("2027-03-09T16:59:59Z"), offer.getExpiresAt());
        assertTrue(offer.canBeAnswered(offer.getExpiresAt().minusSeconds(1)));
        assertFalse(offer.expire("system", offer.getExpiresAt().minusSeconds(1)));
        assertFalse(offer.canBeAnswered(offer.getExpiresAt()));
        assertTrue(offer.expire("system", offer.getExpiresAt()));
        assertFalse(offer.expire("system", offer.getExpiresAt()));
        assertEquals("OFFER_R5", rule(() -> offer.answer(true, null, "candidate", NOW)));
    }

    @Test
    void theStartDateIsCheckedAgainWhenTheOfferIsSentLater() {
        Offer offer = approved(3);
        assertEquals("OFFER_R9", rule(() -> offer.send(ZONE, "5", NOW.plusSeconds(30 * 86_400))));
        assertEquals(OfferStatus.APPROVED, offer.getStatus());
    }

    @Test
    void everyStatusChangeIsRecorded() {
        Offer offer = sent(3);
        offer.answer(false, " Too far ", "candidate", NOW);
        assertEquals(List.of(OfferStatus.DRAFT, OfferStatus.PENDING_APPROVAL, OfferStatus.APPROVED, OfferStatus.SENT,
                OfferStatus.DECLINED), offer.getNewTransitions().stream().map(change -> change.to()).toList());
        assertEquals("Too far", offer.getCloseReason());
        assertEquals("OFFER_R3", rule(() -> offer.withdraw(null, "5", NOW)));
    }

    @Test
    void salariesHaveAtMostTwoDecimals() {
        assertEquals("OFFER_R1", rule(() -> terms("0", 5)));
        assertEquals("OFFER_R1", rule(() -> terms("10.005", 5)));
        assertEquals(new BigDecimal("10.50"), terms("10.5", 5).baseSalary());
        assertEquals("OFFER_R1", rule(() -> terms("10", 0)));
    }

    private static int levels(String salary, OfferCurrency currency, String jobMaximum, OfferPolicy policy) {
        return ApprovalLevels.required(new BigDecimal(salary), currency,
                jobMaximum == null ? null : new BigDecimal(jobMaximum), "VND", policy).size();
    }

    private static Offer approved(int validityDays) {
        Offer offer = Offer.draft(1L, 2L, 1, terms("100", validityDays), "5", NOW);
        offer.submit(List.of(new OfferApproval(1L, 1, 1, ApproverRole.HIRING_MANAGER, 7L, "Manager",
                "m@example.com", "Hiring manager", null, null, null, null, null)), TODAY, "5", NOW);
        offer.decide(true, null, "7", NOW);
        return offer;
    }

    private static Offer sent(int validityDays) {
        Offer offer = approved(validityDays);
        offer.send(ZONE, "5", NOW);
        return offer;
    }

    private static OfferTerms terms(String salary, int validityDays) {
        return new OfferTerms(new BigDecimal(salary), OfferCurrency.VND, TODAY.plusDays(20), validityDays, null, null);
    }

    private static String rule(Runnable action) {
        return assertThrows(RuleViolationException.class, action::run).getRule();
    }
}
