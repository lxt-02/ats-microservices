package com.ats.integration.core;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;

/** The internal API of core-service, for the services that set {@code ats.core.url}. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty("ats.core.url")
@EnableFeignClients(clients = CoreApi.class)
public class CoreClientConfiguration {
}
