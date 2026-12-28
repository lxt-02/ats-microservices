package com.ats.shared.security.access;

import java.util.Optional;

/** Reads grants from their owner: the database in identity-service, its internal API in the other services. */
public interface AccessGrantsLoader {

    /** Empty when the account does not exist or is not active. */
    Optional<AccessGrants> load(Long userId);
}
