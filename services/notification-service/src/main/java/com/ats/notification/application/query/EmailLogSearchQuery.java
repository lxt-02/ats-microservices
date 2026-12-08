package com.ats.notification.application.query;

import java.time.LocalDate;

public record EmailLogSearchQuery(String type, String status, Long applicationId, String recipient, LocalDate from,
                                  LocalDate to, int page, int size) {
}
