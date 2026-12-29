package com.ats.integration.notification;

import com.ats.auth.application.contract.AccountEmail;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/** The internal API of notification-service. */
@FeignClient(name = "notification-service", url = "${ats.notification.url}", path = "/internal")
public interface NotificationApi {

    @PostMapping("/account-emails")
    void sendAccountEmail(@RequestBody AccountEmail email);
}
