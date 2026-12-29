package com.ats.integration.notification;

import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableFeignClients(clients = NotificationApi.class)
public class NotificationClientConfiguration {
}
