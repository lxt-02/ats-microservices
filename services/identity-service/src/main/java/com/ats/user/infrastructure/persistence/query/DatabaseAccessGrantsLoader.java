package com.ats.user.infrastructure.persistence.query;

import com.ats.shared.security.access.AccessGrants;
import com.ats.shared.security.access.AccessGrantsLoader;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.infrastructure.persistence.mapper.RolePermissionMyBatisMapper;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;

/** This service owns the accounts and the permissions of the roles. */
@Component
public class DatabaseAccessGrantsLoader implements AccessGrantsLoader {

    private final UserAccountContract userAccounts;
    private final RolePermissionMyBatisMapper rolePermissions;

    public DatabaseAccessGrantsLoader(UserAccountContract userAccounts, RolePermissionMyBatisMapper rolePermissions) {
        this.userAccounts = userAccounts;
        this.rolePermissions = rolePermissions;
    }

    @Override
    public Optional<AccessGrants> load(Long userId) {
        return userAccounts.findById(userId)
                .filter(user -> UserAccountContract.ACTIVE_STATUS.equals(user.status()))
                .map(user -> new AccessGrants(Set.of(user.role()), rolePermissions.findPermissions(user.role())));
    }
}
