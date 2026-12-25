package com.ats.privacy.application.event;

/** Somebody with data in the system asked for a link to "My personal data" (UC-01.14). */
public record PrivacyLinkRequestedEvent(Long linkId) {
}
