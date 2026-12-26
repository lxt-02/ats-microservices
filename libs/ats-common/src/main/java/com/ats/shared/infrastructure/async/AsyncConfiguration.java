package com.ats.shared.infrastructure.async;

import com.ats.shared.web.CorrelationId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Background work (CV parsing) and scheduled jobs (closing expired job postings). */
@Configuration(proxyBeanMethods = false)
@EnableAsync
@EnableScheduling
public class AsyncConfiguration {

    /** Background work is logged with the id of the request or event that started it (NFR-QA-11). */
    @Bean
    TaskDecorator correlationTaskDecorator() {
        return task -> {
            String id = CorrelationId.currentOrNew();
            return () -> CorrelationId.run(id, task);
        };
    }
}
