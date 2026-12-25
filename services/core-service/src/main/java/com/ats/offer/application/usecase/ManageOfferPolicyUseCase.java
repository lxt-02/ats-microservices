package com.ats.offer.application.usecase;

import com.ats.offer.domain.aggregate.OfferPolicy;
import com.ats.offer.domain.repository.OfferPolicyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** UC-04.7. A new policy applies to offers submitted from now on. */
@Service
public class ManageOfferPolicyUseCase {

    private final OfferPolicyRepository policyRepository;
    private final Clock clock;

    public ManageOfferPolicyUseCase(OfferPolicyRepository policyRepository, Clock clock) {
        this.policyRepository = policyRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public OfferPolicy get() {
        return policyRepository.load();
    }

    @Transactional
    public OfferPolicy save(OfferPolicy policy, String actor) {
        policyRepository.save(policy, actor, clock.instant());
        return policyRepository.load();
    }
}
