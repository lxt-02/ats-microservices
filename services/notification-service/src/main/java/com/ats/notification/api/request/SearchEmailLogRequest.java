package com.ats.notification.api.request;

import com.ats.notification.application.query.EmailLogSearchQuery;
import com.ats.notification.domain.enums.EmailStatus;
import com.ats.notification.domain.enums.EmailType;
import com.ats.shared.web.BasePagination;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record SearchEmailLogRequest(
        EmailType type,
        EmailStatus status,
        Long applicationId,
        @Size(max = 255) String recipient,
        LocalDate from,
        LocalDate to,
        Integer page,
        Integer size
) implements BasePagination {

    @Override
    public String sort() {
        return null;
    }

    public EmailLogSearchQuery toQuery() {
        return new EmailLogSearchQuery(type == null ? null : type.name(), status == null ? null : status.name(),
                applicationId, recipient, from, to, pageOrDefault(), sizeOrDefault());
    }
}
