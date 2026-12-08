package com.ats.auth.infrastructure.persistence.repository;

import com.ats.auth.domain.aggregate.AuthToken;
import com.ats.auth.domain.aggregate.LoginLockout;
import com.ats.auth.domain.enums.AuthTokenPurpose;
import com.ats.auth.domain.repository.AuthTokenRepository;
import com.ats.auth.domain.repository.LoginLockoutRepository;
import com.ats.auth.infrastructure.persistence.mapper.AccountMyBatisMapper;
import com.ats.auth.infrastructure.persistence.record.AuthTokenRecord;
import com.ats.auth.infrastructure.persistence.record.LoginLockoutRecord;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public class MyBatisAccountRepository implements AuthTokenRepository, LoginLockoutRepository {

    private final AccountMyBatisMapper mapper;

    public MyBatisAccountRepository(AccountMyBatisMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public AuthToken save(AuthToken token) {
        if (token.getId() != null) {
            mapper.markTokenUsed(token.getId(), token.getUsedAt());
            return token;
        }
        AuthTokenRecord record = new AuthTokenRecord();
        record.setUserId(token.getUserId());
        record.setPurpose(token.getPurpose().name());
        record.setTokenHash(token.getTokenHash());
        record.setExpiresAt(token.getExpiresAt());
        record.setUsedAt(token.getUsedAt());
        record.setCreatedAt(token.getCreatedAt());
        mapper.insertToken(record);
        return AuthToken.restore(record.getId(), token.getUserId(), token.getPurpose(), token.getTokenHash(),
                token.getExpiresAt(), token.getUsedAt(), token.getCreatedAt());
    }

    @Override
    public Optional<AuthToken> findByHash(String tokenHash) {
        return Optional.ofNullable(mapper.findTokenByHash(tokenHash)).map(record -> AuthToken.restore(record.getId(),
                record.getUserId(), AuthTokenPurpose.valueOf(record.getPurpose()), record.getTokenHash(),
                record.getExpiresAt(), record.getUsedAt(), record.getCreatedAt()));
    }

    @Override
    public int invalidateOpen(Long userId, AuthTokenPurpose purpose, Instant now) {
        return mapper.invalidateOpenTokens(userId, purpose.name(), now);
    }

    @Override
    public LoginLockout findByUserId(Long userId) {
        LoginLockoutRecord record = mapper.findLockout(userId);
        return record == null ? LoginLockout.none(userId) : LoginLockout.restore(userId,
                record.getFailedAttempts() == null ? 0 : record.getFailedAttempts(), record.getLockedUntil(),
                record.getLastFailedAt());
    }

    @Override
    public void save(LoginLockout lockout) {
        LoginLockoutRecord record = new LoginLockoutRecord();
        record.setUserId(lockout.getUserId());
        record.setFailedAttempts(lockout.getFailedAttempts());
        record.setLockedUntil(lockout.getLockedUntil());
        record.setLastFailedAt(lockout.getLastFailedAt());
        if (mapper.updateLockout(record) == 0) {
            mapper.insertLockout(record);
        }
    }
}
