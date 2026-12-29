package com.ats.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * @param trustedProxies how many proxies of our own stand in front of the gateway and add to X-Forwarded-For; 0: the
 *                       header is ignored, because anybody can send it
 * @param partnerApiKeys {@code name=key} of the job boards that send applications for their users
 */
@ConfigurationProperties("ats.gateway")
public record GatewaySettings(int trustedProxies, List<String> partnerApiKeys, String jwtSecret, String jwtIssuer) {

    public GatewaySettings {
        partnerApiKeys = partnerApiKeys == null ? List.of() : List.copyOf(partnerApiKeys);
    }
}
