package com.ats.privacy.domain.repository;

import com.ats.privacy.domain.valueobject.PrivacyNotice;
import com.ats.privacy.domain.valueobject.TalentPoolConsent;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Notices and the agreements to them. */
public interface ConsentRepository {

    PrivacyNotice currentNotice();

    /** Newest first. */
    List<PrivacyNotice> findNotices();

    /** Throws Spring's DuplicateKeyException when the version exists. */
    void publish(PrivacyNotice notice, String actor);

    void give(Long candidateId, boolean talentPool, String noticeVersion, String givenBy, Instant now);

    void withdrawTalentPool(Collection<Long> candidateIds, Instant now);

    /** The latest one per candidate. */
    Map<Long, TalentPoolConsent> findTalentPool(Collection<Long> candidateIds);
}
