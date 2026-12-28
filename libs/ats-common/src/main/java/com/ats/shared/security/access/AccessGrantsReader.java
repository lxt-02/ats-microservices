package com.ats.shared.security.access;

import org.springframework.stereotype.Service;

import java.util.Optional;

/** Current grants of an account: from the cache, or from their owner when they are not cached. */
@Service
public class AccessGrantsReader {

    private final AccessGrantsCache cache;
    private final AccessGrantsLoader loader;

    public AccessGrantsReader(AccessGrantsCache cache, AccessGrantsLoader loader) {
        this.cache = cache;
        this.loader = loader;
    }

    /** Empty when the account does not exist or is not active; that answer is not cached. */
    public Optional<AccessGrants> read(Long userId) {
        Optional<AccessGrants> cached = cache.find(userId);
        if (cached.isPresent()) {
            return cached;
        }
        String version = cache.version(userId);
        Optional<AccessGrants> loaded = loader.load(userId);
        loaded.ifPresent(grants -> cache.put(userId, grants, version));
        return loaded;
    }
}
