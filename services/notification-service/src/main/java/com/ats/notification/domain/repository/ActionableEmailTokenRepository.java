package com.ats.notification.domain.repository;

import com.ats.notification.domain.aggregate.ActionableEmailToken;

import java.util.Optional;

public interface ActionableEmailTokenRepository {

    ActionableEmailToken save(ActionableEmailToken token);

    Optional<ActionableEmailToken> findByHash(String tokenHash);
}
