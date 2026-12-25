package com.ats.offer.infrastructure.persistence.converter;

import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.aggregate.OfferApproval;
import com.ats.offer.domain.enums.ApproverRole;
import com.ats.offer.domain.enums.OfferCurrency;
import com.ats.offer.domain.enums.OfferStatus;
import com.ats.offer.domain.valueobject.OfferTerms;
import com.ats.offer.infrastructure.persistence.record.OfferApprovalRecord;
import com.ats.offer.infrastructure.persistence.record.OfferRecord;

import java.util.List;

public final class OfferPersistenceConverter {

    private OfferPersistenceConverter() {
    }

    public static OfferRecord toRecord(Offer offer) {
        OfferTerms terms = offer.getTerms();
        OfferRecord record = new OfferRecord();
        record.setId(offer.getId());
        record.setApplicationId(offer.getApplicationId());
        record.setJobId(offer.getJobId());
        record.setVersionNo(offer.getVersionNo());
        record.setBaseSalary(terms.baseSalary());
        record.setCurrency(terms.currency() == null ? null : terms.currency().name());
        record.setStartDate(terms.startDate());
        record.setValidityDays(terms.validityDays());
        record.setCandidateNotes(terms.candidateNotes());
        record.setInternalNotes(terms.internalNotes());
        record.setStatus(offer.getStatus().name());
        record.setSubmission(offer.getSubmission());
        record.setSentAt(offer.getSentAt());
        record.setExpiresAt(offer.getExpiresAt());
        record.setClosedAt(offer.getClosedAt());
        record.setCloseReason(offer.getCloseReason());
        record.setVersion(offer.getVersion());
        record.setCreatedAt(offer.getCreatedAt());
        record.setCreatedBy(offer.getCreatedBy());
        record.setUpdatedAt(offer.getUpdatedAt());
        record.setUpdatedBy(offer.getUpdatedBy());
        return record;
    }

    public static OfferApprovalRecord toRecord(Long offerId, OfferApproval step) {
        OfferApprovalRecord record = new OfferApprovalRecord();
        record.setId(step.getId());
        record.setOfferId(offerId);
        record.setSubmission(step.getSubmission());
        record.setApprovalLevel(step.getLevel());
        record.setApproverRole(step.getRole().name());
        record.setApproverUserId(step.getApproverUserId());
        record.setApproverName(step.getApproverName());
        record.setApproverEmail(step.getApproverEmail());
        record.setReason(step.getReason());
        record.setRequestedAt(step.getRequestedAt());
        record.setRemindedAt(step.getRemindedAt());
        record.setApproved(step.getApproved());
        record.setDecisionComment(step.getComment());
        record.setDecidedAt(step.getDecidedAt());
        return record;
    }

    public static Offer toAggregate(OfferRecord record, List<OfferApprovalRecord> approvals) {
        OfferTerms terms = new OfferTerms(record.getBaseSalary(),
                record.getCurrency() == null ? null : OfferCurrency.valueOf(record.getCurrency()),
                record.getStartDate(), record.getValidityDays(), record.getCandidateNotes(),
                record.getInternalNotes());
        return Offer.restore(record.getId(), record.getApplicationId(), record.getJobId(), record.getVersionNo(),
                terms, OfferStatus.valueOf(record.getStatus()), record.getSubmission(),
                approvals.stream().map(OfferPersistenceConverter::toStep).toList(), record.getSentAt(),
                record.getExpiresAt(), record.getClosedAt(), record.getCloseReason(), record.getCreatedAt(),
                record.getCreatedBy(), record.getUpdatedAt(), record.getUpdatedBy(), record.getVersion());
    }

    private static OfferApproval toStep(OfferApprovalRecord record) {
        return new OfferApproval(record.getId(), record.getSubmission(), record.getApprovalLevel(),
                ApproverRole.valueOf(record.getApproverRole()), record.getApproverUserId(), record.getApproverName(),
                record.getApproverEmail(), record.getReason(), record.getRequestedAt(), record.getRemindedAt(),
                record.getApproved(), record.getDecisionComment(), record.getDecidedAt());
    }
}
