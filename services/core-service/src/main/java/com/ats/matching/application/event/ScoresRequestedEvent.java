package com.ats.matching.application.event;

/** Something changed that these scores depend on; handled in the background after the commit. */
public record ScoresRequestedEvent(Long requestId) {
}
