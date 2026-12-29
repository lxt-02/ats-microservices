package com.ats.gateway;

import org.springframework.cloud.gateway.support.ipresolver.XForwardedRemoteAddressResolver;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;

import javax.crypto.spec.SecretKeySpec;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Who sends a request. Only what cannot be made up counts: a partner key we have given out, an access token with our
 * signature, the address of the connection. Access itself is checked by the services.
 */
@Component
public class Callers {

    public static final String API_KEY_HEADER = "X-API-Key";
    private static final String BEARER_PREFIX = "Bearer ";

    private final int trustedProxies;
    private final Map<String, byte[]> partnerKeys = new LinkedHashMap<>();
    private final NimbusJwtDecoder jwt;

    public Callers(GatewaySettings settings) {
        this.trustedProxies = settings.trustedProxies();
        for (String partner : settings.partnerApiKeys()) {
            String[] nameAndKey = partner.split("=", 2);
            if (nameAndKey.length != 2 || nameAndKey[0].isBlank() || nameAndKey[1].trim().length() < 24) {
                throw new IllegalStateException("ats.gateway.partner-api-keys: write name=key with a key of at least 24"
                        + " characters");
            }
            partnerKeys.put(nameAndKey[0].trim(), nameAndKey[1].trim().getBytes(StandardCharsets.UTF_8));
        }
        this.jwt = NimbusJwtDecoder.withSecretKey(new SecretKeySpec(
                settings.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
                .macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> validator = JwtValidators.createDefaultWithIssuer(settings.jwtIssuer());
        jwt.setJwtValidator(validator);
    }

    public Optional<String> partner(ServerWebExchange exchange) {
        String key = exchange.getRequest().getHeaders().getFirst(API_KEY_HEADER);
        if (key == null) {
            return Optional.empty();
        }
        byte[] sent = key.trim().getBytes(StandardCharsets.UTF_8);
        return partnerKeys.entrySet().stream().filter(partner -> MessageDigest.isEqual(partner.getValue(), sent))
                .map(Map.Entry::getKey).findFirst();
    }

    public Optional<String> userId(ServerWebExchange exchange) {
        String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(jwt.decode(authorization.substring(BEARER_PREFIX.length()).trim()).getSubject())
                    .filter(StringUtils::hasText);
        } catch (JwtException invalid) {
            return Optional.empty();
        }
    }

    public String address(ServerWebExchange exchange) {
        InetSocketAddress remote = trustedProxies > 0
                ? XForwardedRemoteAddressResolver.maxTrustedIndex(trustedProxies).resolve(exchange)
                : exchange.getRequest().getRemoteAddress();
        if (remote == null) {
            return "unknown";
        }
        return remote.getAddress() == null ? remote.getHostString() : remote.getAddress().getHostAddress();
    }

    public boolean behindProxy() {
        return trustedProxies > 0;
    }
}
