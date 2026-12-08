package com.ats.auth.domain.repository;

import com.ats.auth.domain.aggregate.LoginLockout;

public interface LoginLockoutRepository {

    LoginLockout findByUserId(Long userId);

    void save(LoginLockout lockout);
}
