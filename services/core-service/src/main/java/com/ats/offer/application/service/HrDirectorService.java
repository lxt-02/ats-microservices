package com.ats.offer.application.service;

import com.ats.offer.application.contract.HrDirector;
import com.ats.offer.domain.repository.OfferPolicyRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class HrDirectorService implements HrDirector {

    private final OfferPolicyRepository policyRepository;

    public HrDirectorService(OfferPolicyRepository policyRepository) {
        this.policyRepository = policyRepository;
    }

    @Override
    public Optional<String> findEmail() {
        return Optional.ofNullable(policyRepository.load().hrDirectorEmail());
    }
}
