package com.ats.gateway;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CallersTest {

    private static final String SECRET = "a-secret-of-the-tests-with-32-characters";
    private static final String KEY = "partner-key-with-24-characters";

    private final KeyResolver direct = keyResolver(0);

    @Test
    void aPartnerComesBeforeAUserAndAUserBeforeAnAddress() throws Exception {
        assertEquals("ip:203.0.113.7", key(direct));
        assertEquals("user:42", key(direct, "Authorization", "Bearer " + token(SECRET, 60)));
        assertEquals("partner:jobboard", key(direct, "Authorization", "Bearer " + token(SECRET, 60), "X-API-Key", KEY));
    }

    /** Otherwise a spammer gets a new bucket for every made-up value. */
    @Test
    void whatTheCallerMakesUpGivesNoNewBucket() throws Exception {
        assertEquals("ip:203.0.113.7", key(direct, "X-API-Key", "made-up-key-with-24-characters"));
        assertEquals("ip:203.0.113.7", key(direct, "Authorization", "Bearer made.up.token"));
        assertEquals("ip:203.0.113.7", key(direct, "Authorization", "Bearer " + token(SECRET + "x", 60)));
        assertEquals("ip:203.0.113.7", key(direct, "Authorization", "Bearer " + token(SECRET, -600)));
        assertEquals("ip:203.0.113.7", key(direct, "X-Forwarded-For", "198.51.100.1"));
    }

    @Test
    void behindOurOwnProxyOnlyTheAddressItAddedCounts() {
        assertEquals("ip:198.51.100.1", key(keyResolver(1), "X-Forwarded-For", "10.9.9.9, 198.51.100.1"));
    }

    @Test
    void aShortPartnerKeyIsRefused() {
        assertThrows(IllegalStateException.class,
                () -> new Callers(new GatewaySettings(0, List.of("jobboard=short"), SECRET, "ats-auth-service")));
    }

    private static KeyResolver keyResolver(int trustedProxies) {
        return new RateLimitKeys().callerKey(new Callers(
                new GatewaySettings(trustedProxies, List.of("jobboard=" + KEY), SECRET, "ats-auth-service")));
    }

    private static String key(KeyResolver resolver, String... headers) {
        MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get("/")
                .remoteAddress(new InetSocketAddress("203.0.113.7", 50000));
        for (int i = 0; i < headers.length; i += 2) {
            request.header(headers[i], headers[i + 1]);
        }
        return resolver.resolve(MockServerWebExchange.from(request)).block();
    }

    private static String token(String secret, int validForSeconds) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), new JWTClaimsSet.Builder().subject("42")
                .issuer("ats-auth-service").expirationTime(Date.from(Instant.now().plusSeconds(validForSeconds))).build());
        jwt.sign(new MACSigner(secret));
        return jwt.serialize();
    }
}
