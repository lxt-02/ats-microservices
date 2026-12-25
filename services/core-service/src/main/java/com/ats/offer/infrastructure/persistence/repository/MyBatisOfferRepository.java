package com.ats.offer.infrastructure.persistence.repository;

import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.aggregate.OfferApproval;
import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.repository.OfferLinkRepository;
import com.ats.offer.domain.repository.OfferRepository;
import com.ats.offer.domain.valueobject.OfferTransition;
import com.ats.offer.infrastructure.persistence.converter.OfferPersistenceConverter;
import com.ats.offer.infrastructure.persistence.mapper.OfferMyBatisMapper;
import com.ats.offer.infrastructure.persistence.record.OfferApprovalRecord;
import com.ats.offer.infrastructure.persistence.record.OfferLinkRecord;
import com.ats.offer.infrastructure.persistence.record.OfferRecord;
import com.ats.shared.exception.ConflictException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class MyBatisOfferRepository implements OfferRepository, OfferLinkRepository {

    private final OfferMyBatisMapper mapper;

    public MyBatisOfferRepository(OfferMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Offer save(Offer offer) {
        OfferRecord record = OfferPersistenceConverter.toRecord(offer);
        if (record.getId() == null) {
            try {
                mapper.insert(record);
            } catch (DuplicateKeyException ex) {
                throw OfferRuleViolation.openOfferExists();
            }
        } else if (mapper.update(record) == 0) {
            throw new ConflictException("This offer was changed by someone else. Reload it and try again.");
        }
        for (OfferApproval step : offer.getApprovals()) {
            OfferApprovalRecord approval = OfferPersistenceConverter.toRecord(record.getId(), step);
            if (approval.getId() == null) {
                mapper.insertApproval(approval);
            } else if (step.getSubmission() == offer.getSubmission()) {
                mapper.updateApproval(approval);
            }
        }
        for (OfferTransition transition : offer.getNewTransitions()) {
            mapper.insertTransition(record.getId(), transition.from() == null ? null : transition.from().name(),
                    transition.to().name(), transition.note(), transition.actor(), transition.at());
        }
        return findById(record.getId()).orElseThrow();
    }

    @Override
    public Optional<Offer> findById(Long id) {
        return toAggregate(mapper.findById(id));
    }

    @Override
    public Optional<Offer> lockById(Long id) {
        return toAggregate(mapper.lockById(id));
    }

    @Override
    public Optional<Offer> lockOpen(Long applicationId) {
        return toAggregate(mapper.lockOpen(applicationId));
    }

    @Override
    public List<Offer> findByApplicationId(Long applicationId) {
        return toAggregates(mapper.findByApplicationId(applicationId));
    }

    @Override
    public void eraseNotes(Long applicationId) {
        mapper.eraseNotes(applicationId);
        mapper.eraseApprovalComments(applicationId);
        mapper.eraseTransitionNotes(applicationId);
    }

    @Override
    public List<Offer> findWaitingFor(Long approverUserId) {
        return toAggregates(mapper.findWaitingFor(approverUserId));
    }

    @Override
    public List<Long> findExpiredIds(Instant now, int limit) {
        return mapper.findExpiredIds(now, limit);
    }

    @Override
    public List<Long> findIdsToRemind(Instant askedBefore, int limit) {
        return mapper.findIdsToRemind(askedBefore, limit);
    }

    @Override
    public void save(String tokenHash, Link link, Instant now) {
        mapper.insertLink(tokenHash, link.offerId(), link.approvalId(), now);
    }

    @Override
    public Optional<Link> find(String tokenHash) {
        OfferLinkRecord record = mapper.findLink(tokenHash);
        return record == null ? Optional.empty()
                : Optional.of(new Link(record.getOfferId(), record.getApprovalId()));
    }

    private Optional<Offer> toAggregate(OfferRecord record) {
        return record == null ? Optional.empty() : Optional.of(toAggregates(List.of(record)).get(0));
    }

    private List<Offer> toAggregates(List<OfferRecord> records) {
        if (records.isEmpty()) {
            return List.of();
        }
        Map<Long, List<OfferApprovalRecord>> approvals = mapper.findApprovals(records.stream()
                        .map(OfferRecord::getId).toList()).stream()
                .collect(Collectors.groupingBy(OfferApprovalRecord::getOfferId));
        return records.stream()
                .map(record -> OfferPersistenceConverter.toAggregate(record,
                        approvals.getOrDefault(record.getId(), List.of())))
                .toList();
    }
}
