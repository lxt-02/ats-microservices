package com.ats.offer.application.usecase;

import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.offer.application.response.OfferFormResponse;
import com.ats.offer.application.response.OfferResponse;
import com.ats.offer.application.service.OfferAccess;
import com.ats.offer.application.service.OfferApprovers;
import com.ats.offer.application.service.OfferAssembler;
import com.ats.offer.application.service.OfferLoader;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.enums.OfferCurrency;
import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.repository.OfferPolicyRepository;
import com.ats.offer.domain.repository.OfferRepository;
import com.ats.offer.domain.valueobject.OfferTerms;
import com.ats.offer.domain.valueobject.RequiredApproval;
import com.ats.shared.exception.ConflictException;
import com.ats.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;

/** UC-02.19, the form: start values, required approvals, save and change a draft. */
@Service
public class DraftOfferUseCase {

    private final OfferRepository offerRepository;
    private final OfferPolicyRepository policyRepository;
    private final OfferLoader loader;
    private final OfferAccess access;
    private final OfferApprovers approvers;
    private final OfferAssembler assembler;
    private final Clock clock;

    public DraftOfferUseCase(OfferRepository offerRepository, OfferPolicyRepository policyRepository,
                             OfferLoader loader, OfferAccess access, OfferApprovers approvers,
                             OfferAssembler assembler, Clock clock) {
        this.offerRepository = offerRepository;
        this.policyRepository = policyRepository;
        this.loader = loader;
        this.access = access;
        this.approvers = approvers;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public OfferFormResponse form(Long applicationId, CurrentUser user) {
        ApplicationInfo application = loader.application(applicationId);
        String jobTitle = access.ensureIsRecruiterOf(application.jobId(), user).title();
        OfferResponse.SalaryRange salary = assembler.jobSalary(application.jobId());
        return new OfferFormResponse(applicationId, application.candidateName(), jobTitle,
                assembler.team(applicationId), salary.currency(), policyRepository.load().defaultValidityDays(),
                salary, OfferFormResponse.names(OfferCurrency.values()));
    }

    @Transactional(readOnly = true)
    public List<RequiredApproval> requiredApprovals(Long applicationId, BigDecimal salary, OfferCurrency currency,
                                                    CurrentUser user) {
        ApplicationInfo application = loader.application(applicationId);
        access.ensureIsRecruiterOf(application.jobId(), user);
        return approvers.preview(application.jobId(), salary, currency);
    }

    @Transactional
    public OfferResponse create(Long applicationId, OfferTerms terms, CurrentUser user) {
        ApplicationInfo application = loader.application(applicationId);
        access.ensureIsRecruiterOf(application.jobId(), user);
        OfferLoader.ensureOffered(application);
        List<Offer> versions = offerRepository.findByApplicationId(applicationId);
        if (versions.stream().anyMatch(offer -> offer.getStatus().isOpen())) {
            throw OfferRuleViolation.openOfferExists();
        }
        return assembler.toResponse(offerRepository.save(Offer.draft(applicationId, application.jobId(),
                versions.size() + 1, terms, user.actor(), clock.instant())));
    }

    /** {@code version} is the one the form was opened with. */
    @Transactional
    public OfferResponse edit(Long offerId, OfferTerms terms, Integer version, CurrentUser user) {
        Offer offer = loader.lock(offerId);
        access.ensureIsRecruiterOf(offer.getJobId(), user);
        if (version != null && version != offer.getVersion()) {
            throw new ConflictException("This offer was changed by someone else. Reload it and try again.");
        }
        offer.edit(terms, user.actor(), clock.instant());
        return assembler.toResponse(offerRepository.save(offer));
    }
}
