package com.ats.matching.api.request;

import com.ats.shared.web.BasePagination;

public record ListRankedRequest(Integer page, Integer size, String sort) implements BasePagination {
}
