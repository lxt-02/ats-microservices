package com.ats.privacy.infrastructure.persistence.repository;

import com.ats.privacy.domain.repository.PrivacyLinkRepository;
import com.ats.privacy.infrastructure.persistence.mapper.PrivacyMyBatisMapper;
import com.ats.privacy.infrastructure.persistence.record.PrivacyLinkRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public class MyBatisPrivacyLinkRepository implements PrivacyLinkRepository {

    private final PrivacyMyBatisMapper mapper;

    public MyBatisPrivacyLinkRepository(PrivacyMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Long create(String email, Instant now, Instant expiresAt) {
        PrivacyLinkRecord record = new PrivacyLinkRecord();
        record.setEmail(email);
        record.setCreatedAt(now);
        record.setExpiresAt(expiresAt);
        mapper.insertLink(record);
        return record.getId();
    }

    @Override
    public boolean existsSince(String email, Instant since) {
        return mapper.existsLinkSince(email, since);
    }

    @Override
    public Optional<Link> renewToken(Long id, String tokenHash, Instant now) {
        return mapper.updateLinkToken(id, tokenHash, now) == 0 ? Optional.empty() : findValid(tokenHash, now);
    }

    @Override
    public Optional<Link> findValid(String tokenHash, Instant now) {
        return Optional.ofNullable(mapper.findLink(tokenHash, now))
                .map(record -> new Link(record.getId(), record.getEmail(), record.getExpiresAt()));
    }

    @Override
    public Optional<Link> take(String tokenHash, Instant now) {
        return findValid(tokenHash, now).filter(link -> mapper.deleteLink(link.id()) == 1);
    }

    @Override
    public void deleteExpired(Instant now) {
        mapper.deleteExpiredLinks(now);
    }
}
