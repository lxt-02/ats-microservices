package com.ats.auth.infrastructure.oauth;

import com.ats.auth.application.port.out.LinkedInIdentityProvider;
import com.ats.auth.infrastructure.configuration.LinkedInOAuthProperties;
import com.ats.shared.exception.AuthenticationFailedException;
import com.ats.shared.exception.ExternalServiceException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

/**
 * LinkedIn adapter (OpenID Connect): consent URL, code → access token, then the userinfo endpoint for the member's
 * id ({@code sub}), name and verified email.
 */
@Component
public class LinkedInOAuthClient implements LinkedInIdentityProvider {

    private static final Logger log = LoggerFactory.getLogger(LinkedInOAuthClient.class);

    private final LinkedInOAuthProperties properties;
    private final RestClient restClient;

    public LinkedInOAuthClient(LinkedInOAuthProperties properties, ObjectProvider<RestClient.Builder> builder) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeout());
        requestFactory.setReadTimeout(properties.getReadTimeout());
        this.restClient = builder.getIfAvailable(RestClient::builder).requestFactory(requestFactory).build();
    }

    @Override
    public String resolveRedirectUri(String requestedRedirectUri) {
        if (requestedRedirectUri == null || requestedRedirectUri.isBlank()) {
            if (properties.getRedirectUri() == null) {
                throw new IllegalStateException("LinkedIn redirect URI is not configured");
            }
            return properties.getRedirectUri();
        }
        if (!properties.effectiveAllowedRedirectUris().contains(requestedRedirectUri.trim())) {
            throw new IllegalArgumentException("Redirect URI is not allowed");
        }
        return requestedRedirectUri.trim();
    }

    @Override
    public URI buildAuthorizationUri(String state, String redirectUri) {
        return UriComponentsBuilder.fromUriString(properties.getAuthorizationUri())
                .queryParam("response_type", "code")
                .queryParam("client_id", require(properties.getClientId(), "LinkedIn client id"))
                .queryParam("redirect_uri", redirectUri)
                .queryParam("state", state)
                .queryParam("scope", properties.getScopes())
                .build().encode().toUri();
    }

    @Override
    public ExternalIdentity exchangeAuthorizationCode(String code, String redirectUri) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", redirectUri);
        form.add("client_id", require(properties.getClientId(), "LinkedIn client id"));
        form.add("client_secret", require(properties.getClientSecret(), "LinkedIn client secret"));
        try {
            TokenResponse token = restClient.post().uri(properties.getTokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().body(TokenResponse.class);
            if (token == null || token.accessToken() == null) {
                throw new AuthenticationFailedException("LinkedIn did not return an access token");
            }
            UserInfo info = restClient.get().uri(properties.getUserInfoUri())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token.accessToken())
                    .retrieve().body(UserInfo.class);
            if (info == null || info.sub() == null || info.email() == null) {
                throw new AuthenticationFailedException("LinkedIn did not return the member's id and email");
            }
            if (!Boolean.TRUE.equals(info.emailVerified())) {
                throw new AuthenticationFailedException("Your LinkedIn email address is not verified");
            }
            return new ExternalIdentity(info.sub(), info.email(), info.name());
        } catch (HttpClientErrorException ex) {
            log.info("LinkedIn rejected the sign-in: {} {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            throw new AuthenticationFailedException("LinkedIn rejected the authorization code");
        } catch (RestClientException ex) {
            log.warn("LinkedIn call failed", ex);
            throw new ExternalServiceException("LinkedIn sign-in is temporarily unavailable", ex);
        }
    }

    private static String require(String value, String what) {
        if (value == null) {
            throw new IllegalStateException(what + " is not configured");
        }
        return value;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenResponse(@JsonProperty("access_token") String accessToken) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record UserInfo(String sub, String name, String email, @JsonProperty("email_verified") Boolean emailVerified) {
    }
}
