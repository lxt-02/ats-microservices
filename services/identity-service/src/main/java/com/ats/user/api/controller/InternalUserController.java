package com.ats.user.api.controller;

import com.ats.shared.exception.ResourceNotFoundException;
import com.ats.shared.security.access.AccessGrants;
import com.ats.shared.security.access.AccessGrantsLoader;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Service-to-service API behind {@link UserAccountContract}; guarded by the internal token, not by user JWTs. */
@RestController
@RequestMapping("/internal/users")
public class InternalUserController {

    private final UserAccountContract userAccounts;
    private final AccessGrantsLoader accessGrants;

    public InternalUserController(UserAccountContract userAccounts, AccessGrantsLoader accessGrants) {
        this.userAccounts = userAccounts;
        this.accessGrants = accessGrants;
    }

    /** Active accounts with this role. */
    @GetMapping
    public List<UserResponse> findByRole(@RequestParam String role) {
        return userAccounts.findActiveByRole(role);
    }

    @GetMapping("/{id}")
    public UserResponse findById(@PathVariable Long id) {
        return userAccounts.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    /** What the account may do; 404 when it is unknown or not active. */
    @GetMapping("/{id}/grants")
    public AccessGrants findGrants(@PathVariable Long id) {
        return accessGrants.load(id).orElseThrow(() -> new ResourceNotFoundException("No active user"));
    }
}
