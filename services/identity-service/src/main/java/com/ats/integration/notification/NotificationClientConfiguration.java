package com.ats.integration.notification;

import com.ats.shared.web.InternalApiClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class NotificationClientConfiguration {

    @Bean
    InternalApiClient notificationApi(RestClient.Builder builder, @Value("${ats.notification.url}") String url,
                                      @Value("${ats.internal.token}") String token) {
        return new InternalApiClient(builder, "Notification service", url, token);
    }
}
