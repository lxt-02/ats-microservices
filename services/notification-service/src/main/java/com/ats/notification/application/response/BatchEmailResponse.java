package com.ats.notification.application.response;

import java.util.List;

/** Emails queued for background sending and the items left out, with the reason. */
public record BatchEmailResponse(int queued, List<Skipped> skipped) {

    public record Skipped(Long id, String reason) {
    }
}
