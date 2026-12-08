package com.ats.notification.api.request;

import jakarta.validation.constraints.Size;

/** Unsaved changes to preview; empty = the saved template. */
public record PreviewEmailTemplateRequest(@Size(max = 255) String subject, @Size(max = 50000) String bodyHtml) {
}
