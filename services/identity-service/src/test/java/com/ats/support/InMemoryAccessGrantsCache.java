package com.ats.support;

import com.ats.shared.security.access.AccessGrants;
import com.ats.shared.security.access.AccessGrantsCache;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Takes the place of Redis in the tests of this service; entries stay until they are evicted. */
@Primary
@Component
public class InMemoryAccessGrantsCache implements AccessGrantsCache {

    private final Map<Long, AccessGrants> entries = new ConcurrentHashMap<>();

    @Override
    public Optional<AccessGrants> find(Long userId) {
        return Optional.ofNullable(entries.get(userId));
    }

    @Override
    public String version(Long userId) {
        return "0";
    }

    @Override
    public void put(Long userId, AccessGrants grants, String expectedVersion) {
        entries.put(userId, grants);
    }

    @Override
    public void evict(Long userId) {
        entries.remove(userId);
    }
}
