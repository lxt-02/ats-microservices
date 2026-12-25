package com.ats.privacy.infrastructure.persistence.repository;

import com.ats.privacy.domain.repository.ConsentRepository;
import com.ats.privacy.domain.valueobject.PrivacyNotice;
import com.ats.privacy.domain.valueobject.TalentPoolConsent;
import com.ats.privacy.infrastructure.persistence.mapper.PrivacyMyBatisMapper;
import com.ats.privacy.infrastructure.persistence.record.PrivacyNoticeRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Repository
public class MyBatisConsentRepository implements ConsentRepository {

    private static final int MAX_NOTICES = 100;

    private final PrivacyMyBatisMapper mapper;

    public MyBatisConsentRepository(PrivacyMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public PrivacyNotice currentNotice() {
        return toNotice(mapper.findNotices(1).getFirst());
    }

    @Override
    public List<PrivacyNotice> findNotices() {
        return mapper.findNotices(MAX_NOTICES).stream().map(MyBatisConsentRepository::toNotice).toList();
    }

    @Override
    public void publish(PrivacyNotice notice, String actor) {
        mapper.insertNotice(notice.version(), notice.content(), notice.publishedAt(), actor);
    }

    @Override
    public void give(Long candidateId, boolean talentPool, String noticeVersion, String givenBy, Instant now) {
        mapper.insertConsent(candidateId, talentPool ? "TALENT_POOL" : "RECRUITMENT", noticeVersion, givenBy, now);
    }

    @Override
    public void withdrawTalentPool(Collection<Long> candidateIds, Instant now) {
        mapper.withdrawTalentPool(candidateIds, now);
    }

    @Override
    public Map<Long, TalentPoolConsent> findTalentPool(Collection<Long> candidateIds) {
        return candidateIds.isEmpty() ? Map.of() : mapper.findTalentPool(candidateIds).stream()
                .map(record -> new TalentPoolConsent(record.getCandidateId(), record.getGivenAt(),
                        record.getWithdrawnAt()))
                .collect(Collectors.toMap(TalentPoolConsent::candidateId, Function.identity()));
    }

    private static PrivacyNotice toNotice(PrivacyNoticeRecord record) {
        return new PrivacyNotice(record.getVersion(), record.getContent(), record.getPublishedAt());
    }
}
