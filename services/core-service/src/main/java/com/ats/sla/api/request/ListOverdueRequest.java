package com.ats.sla.api.request;

import com.ats.shared.web.BasePagination;

public record ListOverdueRequest(Integer page, Integer size, String sort) implements BasePagination {
}
