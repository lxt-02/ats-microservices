package com.ats.shared.security.access;

import com.ats.shared.exception.ExternalServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** Keys: {@code ats:auth:grants:{userId}} (JSON) and {@code ats:auth:grants-version:{userId}} (a counter). */
@Component
public class RedisAccessGrantsCache implements AccessGrantsCache {

    private static final Logger log = LoggerFactory.getLogger(RedisAccessGrantsCache.class);
    private static final String GRANTS = "ats:auth:grants:";
    private static final String VERSION = "ats:auth:grants-version:";
    private static final String NEVER_EVICTED = "0";
    /** Much longer than any request, so a counter never starts again while a request holds its old value. */
    private static final Duration VERSION_TTL = Duration.ofHours(8);

    private static final DefaultRedisScript<Long> PUT_IF_CURRENT = new DefaultRedisScript<>("""
            if (redis.call('GET', KEYS[2]) or '0') ~= ARGV[3] then return 0 end
            redis.call('SET', KEYS[1], ARGV[1], 'PX', ARGV[2])
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> EVICT = new DefaultRedisScript<>("""
            redis.call('INCR', KEYS[2])
            redis.call('PEXPIRE', KEYS[2], ARGV[1])
            return redis.call('DEL', KEYS[1])
            """, Long.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final Duration ttl;

    public RedisAccessGrantsCache(StringRedisTemplate redis, ObjectMapper json,
                                  @Value("${ats.security.grants-ttl:10m}") Duration ttl) {
        this.redis = redis;
        this.json = json;
        this.ttl = ttl;
    }

    @Override
    public Optional<AccessGrants> find(Long userId) {
        String value = call(() -> redis.opsForValue().get(GRANTS + userId));
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(json.readValue(value, AccessGrants.class));
        } catch (JacksonException ex) {
            log.warn("Cached grants of user {} are unreadable and will be loaded again", userId);
            return Optional.empty();
        }
    }

    @Override
    public String version(Long userId) {
        String version = call(() -> redis.opsForValue().get(VERSION + userId));
        return version == null ? NEVER_EVICTED : version;
    }

    @Override
    public void put(Long userId, AccessGrants grants, String expectedVersion) {
        String value = json.writeValueAsString(grants);
        call(() -> redis.execute(PUT_IF_CURRENT, keys(userId), value, String.valueOf(ttl.toMillis()),
                expectedVersion));
    }

    @Override
    public void evict(Long userId) {
        evictNow(userId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        evictNow(userId);
                    } catch (ExternalServiceException ex) {
                        log.warn("Could not evict the grants of user {} after the commit; they expire in {}", userId,
                                ttl, ex);
                    }
                }
            });
        }
    }

    private void evictNow(Long userId) {
        call(() -> redis.execute(EVICT, keys(userId), String.valueOf(VERSION_TTL.toMillis())));
    }

    private static List<String> keys(Long userId) {
        return List.of(GRANTS + userId, VERSION + userId);
    }

    private static <T> T call(Supplier<T> command) {
        try {
            return command.get();
        } catch (DataAccessException ex) {
            throw new ExternalServiceException("The permission store is unavailable", ex);
        }
    }
}
