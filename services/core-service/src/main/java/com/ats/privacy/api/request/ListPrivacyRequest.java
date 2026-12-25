package com.ats.privacy.api.request;

import com.ats.shared.web.BasePagination;

/** Only open requests, unless {@code all} is true. */
public record ListPrivacyRequest(Boolean all, Integer page, Integer size, String sort) implements BasePagination {
}
