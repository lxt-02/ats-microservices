package com.ats.notification.application.port.out;

import com.ats.notification.application.query.EmailLogSearchQuery;
import com.ats.notification.application.response.EmailLogResponse;
import com.ats.shared.web.PageResponse;

public interface EmailLogReadQuery {

    PageResponse<EmailLogResponse> search(EmailLogSearchQuery query);
}
