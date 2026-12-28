package com.ats.shared.security.access;

import java.util.Set;

/** What an active account may do right now: its role and the permissions of that role. */
public record AccessGrants(Set<String> roles, Set<String> permissions) {

    public AccessGrants {
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }
}
