package com.ats.auth.infrastructure.persistence.mapper;

import com.ats.auth.infrastructure.persistence.record.AuthTokenRecord;
import com.ats.auth.infrastructure.persistence.record.LoginLockoutRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.Instant;

@Mapper
public interface AccountMyBatisMapper {

    int insertToken(AuthTokenRecord record);

    int markTokenUsed(@Param("id") Long id, @Param("usedAt") Instant usedAt);

    AuthTokenRecord findTokenByHash(@Param("hash") String hash);

    int invalidateOpenTokens(@Param("userId") Long userId, @Param("purpose") String purpose,
                             @Param("now") Instant now);

    LoginLockoutRecord findLockout(@Param("userId") Long userId);

    int insertLockout(LoginLockoutRecord record);

    int updateLockout(LoginLockoutRecord record);
}
