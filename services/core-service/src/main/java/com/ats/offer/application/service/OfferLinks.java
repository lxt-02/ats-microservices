package com.ats.offer.application.service;

import com.ats.offer.domain.exception.OfferRuleViolation;
import com.ats.offer.domain.repository.OfferLinkRepository;
import com.ats.offer.domain.repository.OfferLinkRepository.Link;
import com.ats.shared.security.SecureTokens;
import org.springframework.stereotype.Component;

import java.time.Clock;

/** BRULE-20: links with a random token, stored as a hash. A link is tied to one offer or one approval step. */
@Component
public class OfferLinks {

    private static final int TOKEN_BYTES = 32;
    private static final int MAX_LENGTH = 200;

    private final OfferLinkRepository linkRepository;
    private final Clock clock;

    public OfferLinks(OfferLinkRepository linkRepository, Clock clock) {
        this.linkRepository = linkRepository;
        this.clock = clock;
    }

    /** The only moment the token itself is known. */
    public String issue(Link link) {
        String token = SecureTokens.randomUrlSafe(TOKEN_BYTES);
        linkRepository.save(SecureTokens.sha256Hex(token), link, clock.instant());
        return token;
    }

    public Link candidate(String token) {
        Link link = find(token);
        if (link.approvalId() != null) {
            throw OfferRuleViolation.unavailable();
        }
        return link;
    }

    public Link approval(String token) {
        Link link = find(token);
        if (link.approvalId() == null) {
            throw OfferRuleViolation.unavailable();
        }
        return link;
    }

    private Link find(String token) {
        if (token.length() > MAX_LENGTH) {
            throw OfferRuleViolation.unavailable();
        }
        return linkRepository.find(SecureTokens.sha256Hex(token)).orElseThrow(OfferRuleViolation::unavailable);
    }
}
