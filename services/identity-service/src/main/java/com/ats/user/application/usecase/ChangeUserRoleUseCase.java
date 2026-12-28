package com.ats.user.application.usecase;

import com.ats.shared.security.access.AccessGrantsCache;
import com.ats.user.application.command.ChangeUserRoleCommand;
import com.ats.user.application.response.UserResponse;
import com.ats.user.application.service.UserResponses;
import com.ats.user.application.service.UserLoader;
import com.ats.user.domain.aggregate.User;
import com.ats.user.domain.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChangeUserRoleUseCase {

    private final UserRepository userRepository;
    private final UserLoader userLoader;
    private final AccessGrantsCache grants;

    public ChangeUserRoleUseCase(UserRepository userRepository, UserLoader userLoader, AccessGrantsCache grants) {
        this.userRepository = userRepository;
        this.userLoader = userLoader;
        this.grants = grants;
    }

    @Transactional
    public UserResponse execute(ChangeUserRoleCommand command, String actor) {
        User user = userLoader.load(command.id());
        user.changeRole(command.role(), actor);
        User saved = userRepository.save(user);
        grants.evict(command.id());
        return UserResponses.from(saved);
    }
}
