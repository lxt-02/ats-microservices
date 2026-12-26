package com.ats.user.application.service;

import com.ats.user.domain.aggregate.User;
import com.ats.user.domain.enums.UserRole;
import com.ats.user.domain.repository.UserRepository;
import com.ats.user.domain.valueobject.Email;
import com.ats.user.domain.valueobject.PhoneNumber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * An admin creates every internal account, so the first one comes from the settings: on a system without admins the
 * address {@code ats.first-admin-email} gets an account without a password. It signs in with Google, or with the
 * company account once SSO is configured.
 */
@Component
public class FirstAdmin implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FirstAdmin.class);

    private final UserRepository users;
    private final String email;

    public FirstAdmin(UserRepository users, @Value("${ats.first-admin-email:}") String email) {
        this.users = users;
        this.email = email;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        if (email.isBlank() || !users.findActiveByRole(UserRole.ADMIN).isEmpty()) {
            return;
        }
        if (users.existsByEmail(Email.of(email))) {
            log.warn("The address of the first admin already has an account; it is not changed");
            return;
        }
        users.save(User.create("Administrator", Email.of(email), null, PhoneNumber.of(null), UserRole.ADMIN, null,
                "system"));
        log.info("Created the first admin account");
    }
}
