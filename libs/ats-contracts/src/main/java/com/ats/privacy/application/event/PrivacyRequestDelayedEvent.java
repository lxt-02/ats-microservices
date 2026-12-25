package com.ats.privacy.application.event;

import java.util.List;

/** Admins are told that these services have not confirmed an erasure within 24 hours. */
public record PrivacyRequestDelayedEvent(Long requestId, List<String> pendingServices) {
}
