package com.ats.offer.infrastructure.persistence.repository;

import com.ats.offer.domain.aggregate.OfferPolicy;
import com.ats.offer.domain.enums.OfferCurrency;
import com.ats.offer.domain.repository.OfferPolicyRepository;
import com.ats.offer.infrastructure.persistence.mapper.OfferMyBatisMapper;
import com.ats.offer.infrastructure.persistence.record.OfferPolicyRecord;
import com.ats.offer.infrastructure.persistence.record.SalaryLimitRecord;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;

@Repository
public class MyBatisOfferPolicyRepository implements OfferPolicyRepository {

    private final OfferMyBatisMapper mapper;

    public MyBatisOfferPolicyRepository(OfferMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public OfferPolicy load() {
        return toPolicy(mapper.findPolicy());
    }

    @Override
    public void save(OfferPolicy policy, String actor, Instant now) {
        OfferPolicy old = toPolicy(mapper.lockPolicy());
        mapper.updatePolicy(policy.hrDirectorEmail(), policy.defaultValidityDays());
        mapper.deleteLimits();
        policy.limits().forEach((currency, limit) -> mapper.insertLimit(currency.name(), limit));
        mapper.insertPolicyChange(describe(old), describe(policy), actor, now);
    }

    private OfferPolicy toPolicy(OfferPolicyRecord record) {
        Map<OfferCurrency, BigDecimal> limits = new EnumMap<>(OfferCurrency.class);
        for (SalaryLimitRecord limit : mapper.findLimits()) {
            limits.put(OfferCurrency.valueOf(limit.getCurrency()), limit.getMaxSalary());
        }
        return new OfferPolicy(record.getHrDirectorEmail(), record.getDefaultValidityDays(), limits);
    }

    private static String describe(OfferPolicy policy) {
        return "hrDirectorEmail=" + policy.hrDirectorEmail() + ", defaultValidityDays="
                + policy.defaultValidityDays() + ", limits=" + policy.limits();
    }
}
