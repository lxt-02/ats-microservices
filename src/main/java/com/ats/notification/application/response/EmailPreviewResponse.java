package com.ats.notification.application.response;

public record EmailPreviewResponse(String subject, String bodyHtml, String bodyText) {
}
