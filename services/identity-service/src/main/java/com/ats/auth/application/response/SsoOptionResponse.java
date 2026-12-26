package com.ats.auth.application.response;

import com.ats.auth.domain.enums.SsoProviderType;

/** A company sign-in that is switched on; public, so without any settings. */
public record SsoOptionResponse(Long id, SsoProviderType provider) {
}
