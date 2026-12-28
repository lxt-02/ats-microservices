package com.ats.shared.security.access;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.stream.Stream;

/** Grants as Spring Security authorities. The prefixes keep a permission from being taken for a role. */
public final class AccessAuthorities {

    public static final String ROLE_PREFIX = "ROLE_";
    public static final String PERMISSION_PREFIX = "PERM_";

    private AccessAuthorities() {
    }

    public static List<GrantedAuthority> of(AccessGrants grants) {
        return Stream.concat(grants.roles().stream().map(role -> ROLE_PREFIX + role),
                        grants.permissions().stream().map(permission -> PERMISSION_PREFIX + permission))
                .<GrantedAuthority>map(SimpleGrantedAuthority::new).toList();
    }
}
