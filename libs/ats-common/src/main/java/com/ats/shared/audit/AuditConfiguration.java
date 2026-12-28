package com.ats.shared.audit;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuditProperties.class)
public class AuditConfiguration {

    @Bean
    @ConditionalOnProperty(name = "ats.audit.local", havingValue = "false", matchIfMissing = true)
    AuditTrail eventAuditTrail(ApplicationEventPublisher events) {
        return new EventAuditTrail(events);
    }

    /** Found by the MyBatis starter. The trail itself writes to the database, so it is only looked up when used. */
    @Bean
    static AuditInterceptor auditInterceptor(ObjectProvider<AuditProperties> properties,
                                             ObjectProvider<AuditTrail> trail, ObjectProvider<Clock> clock) {
        return new AuditInterceptor(properties, trail, clock);
    }
}
