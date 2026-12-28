package com.ats.shared.security.access;

import com.ats.shared.exception.ExternalServiceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Against a real Redis: {@code ATS_TEST_REDIS_PORT=6379 mvn test}. */
class RedisAccessGrantsCacheTest {

    private static final AccessGrants RECRUITER = new AccessGrants(Set.of("RECRUITER"), Set.of("JOB_VIEW"));

    private final long userId = ThreadLocalRandom.current().nextLong(1_000_000_000L, Long.MAX_VALUE);
    private LettuceConnectionFactory connections;

    @BeforeEach
    void setUp() {
        String port = System.getenv("ATS_TEST_REDIS_PORT");
        // Without the variable: a port on which nothing listens
        connections = new LettuceConnectionFactory("localhost", port == null ? 1 : Integer.parseInt(port));
        connections.afterPropertiesSet();
        connections.start();
    }

    @AfterEach
    void tearDown() {
        connections.destroy();
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "ATS_TEST_REDIS_PORT", matches = "\\d+")
    void grantsAreKeptUntilTheyExpireOrAreEvicted() throws Exception {
        AccessGrantsCache cache = cache(Duration.ofMillis(300));
        cache.put(userId, RECRUITER, cache.version(userId));
        assertEquals(Optional.of(RECRUITER), cache.find(userId));
        Thread.sleep(500);
        assertEquals(Optional.empty(), cache.find(userId));

        cache = cache(Duration.ofMinutes(1));
        cache.put(userId, RECRUITER, cache.version(userId));
        cache.evict(userId);
        assertEquals(Optional.empty(), cache.find(userId));
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "ATS_TEST_REDIS_PORT", matches = "\\d+")
    void grantsReadBeforeAnEvictionAreNotStoredAfterIt() {
        AccessGrantsCache cache = cache(Duration.ofMinutes(1));
        String version = cache.version(userId);
        cache.evict(userId);
        cache.put(userId, RECRUITER, version);
        assertEquals(Optional.empty(), cache.find(userId));
        cache.put(userId, RECRUITER, cache.version(userId));
        assertEquals(Optional.of(RECRUITER), cache.find(userId));
        cache.evict(userId);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "ATS_TEST_REDIS_PORT", matches = "\\d+")
    void inATransactionTheEvictionRunsAgainAfterTheCommit() {
        AccessGrantsCache cache = cache(Duration.ofMinutes(1));
        TransactionSynchronizationManager.initSynchronization();
        try {
            cache.evict(userId);
            // Another request reads the old data before the commit
            cache.put(userId, RECRUITER, cache.version(userId));
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
        assertEquals(Optional.empty(), cache.find(userId));
    }

    @Test
    void withoutRedisNothingIsAnswered() {
        connections.destroy();
        connections = new LettuceConnectionFactory("localhost", 1);
        connections.afterPropertiesSet();
        connections.start();
        AccessGrantsCache cache = cache(Duration.ofMinutes(1));
        assertThrows(ExternalServiceException.class, () -> cache.find(userId));
        assertThrows(ExternalServiceException.class, () -> cache.evict(userId));
    }

    private AccessGrantsCache cache(Duration ttl) {
        return new RedisAccessGrantsCache(new StringRedisTemplate(connections), JsonMapper.builder().build(), ttl);
    }
}
