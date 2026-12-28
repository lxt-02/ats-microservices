package com.ats.user.application.usecase;

import com.ats.shared.security.access.AccessGrantsCache;
import com.ats.user.application.command.ChangeUserStatusCommand;
import com.ats.user.application.response.UserResponse;
import com.ats.user.application.service.UserResponses;
import com.ats.user.application.service.UserLoader;
import com.ats.user.domain.aggregate.User;
import com.ats.user.domain.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChangeUserStatusUseCase {

    private final UserRepository userRepository;
    private final UserLoader userLoader;
    private final AccessGrantsCache grants;

    public ChangeUserStatusUseCase(UserRepository userRepository, UserLoader userLoader, AccessGrantsCache grants) {
        this.userRepository = userRepository;
        this.userLoader = userLoader;
        this.grants = grants;
    }

    @Transactional
    public UserResponse execute(ChangeUserStatusCommand command, String actor) {
        if (command.status() == null) {
            throw new IllegalArgumentException("User status is required");
        }
        User user = userLoader.load(command.id());
        switch (command.status()) {
            case ACTIVE -> user.activate(actor);
            case INACTIVE -> user.deactivate(actor);
            case LOCKED -> user.lock(actor);
        }
        User saved = userRepository.save(user);
        grants.evict(command.id());
        return UserResponses.from(saved);
    }
}
