package com.ats.auth.application.response;

import com.ats.user.application.response.UserResponse;

/** {@code newUser} is true when this login created the account. */
public record LoginResponse(UserResponse user, AuthTokenResponse tokens, boolean newUser) {
}
