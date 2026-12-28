package com.ats.shared.messaging;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/** {@code ats.messaging.*} */
@Component
@ConfigurationProperties(prefix = "ats.messaging")
public class MessagingProperties {

    /** false: events are saved in the outbox but neither sent nor received (tests without a broker). */
    private boolean enabled = true;
    private String topic = "ats.events";
    private String failedTopic = "ats.events.failed";
    /** Waiting time before the 2nd and the 3rd attempt; then the event goes to the failed list (BRULE-30). */
    private List<Duration> retryDelays = List.of(Duration.ofSeconds(5), Duration.ofSeconds(30));

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public String getFailedTopic() { return failedTopic; }
    public void setFailedTopic(String failedTopic) { this.failedTopic = failedTopic; }
    public List<Duration> getRetryDelays() { return retryDelays; }
    public void setRetryDelays(List<Duration> retryDelays) { this.retryDelays = retryDelays; }
}
