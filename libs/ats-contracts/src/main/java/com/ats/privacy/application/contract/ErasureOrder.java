package com.ats.privacy.application.contract;

import java.util.List;

/** Whose data another service has to erase. {@code email} may be null for a CV that never had one. */
public record ErasureOrder(Long requestId, String email, List<Long> candidateIds, List<Long> applicationIds) {
}
