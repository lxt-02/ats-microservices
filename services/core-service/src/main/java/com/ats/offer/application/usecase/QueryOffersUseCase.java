package com.ats.offer.application.usecase;

import com.ats.candidate.application.contract.ApplicationInfo;
import com.ats.offer.application.response.OfferResponse;
import com.ats.offer.application.service.OfferAccess;
import com.ats.offer.application.service.OfferAssembler;
import com.ats.offer.application.service.OfferLoader;
import com.ats.offer.domain.aggregate.Offer;
import com.ats.offer.domain.repository.OfferRepository;
import com.ats.shared.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class QueryOffersUseCase {

    private final OfferRepository offerRepository;
    private final OfferLoader loader;
    private final OfferAccess access;
    private final OfferAssembler assembler;

    public QueryOffersUseCase(OfferRepository offerRepository, OfferLoader loader, OfferAccess access,
                              OfferAssembler assembler) {
        this.offerRepository = offerRepository;
        this.loader = loader;
        this.access = access;
        this.assembler = assembler;
    }

    @Transactional(readOnly = true)
    public OfferResponse get(Long offerId, CurrentUser user) {
        Offer offer = loader.load(offerId);
        access.ensureCanView(offer, user);
        return assembler.toResponse(offer);
    }

    /** Every version for the recruiter, newest first; an approver only sees the ones they were asked about. */
    @Transactional(readOnly = true)
    public List<OfferResponse> ofApplication(Long applicationId, CurrentUser user) {
        ApplicationInfo application = loader.application(applicationId);
        List<Offer> offers = offerRepository.findByApplicationId(applicationId);
        if (!access.isRecruiterOf(application.jobId(), user)) {
            offers = offers.stream().filter(offer -> OfferAccess.isApproverOf(offer, user)).toList();
            if (offers.isEmpty()) {
                throw OfferAccess.denied();
            }
        }
        return offers.stream().map(assembler::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<OfferResponse> waitingFor(CurrentUser user) {
        return offerRepository.findWaitingFor(user.userId()).stream().map(assembler::toResponse).toList();
    }
}
