package com.ats.auth.infrastructure.oauth;

import com.ats.auth.application.port.out.EnterpriseIdentityProvider;
import com.ats.auth.domain.aggregate.SsoConfiguration;
import com.ats.auth.domain.exception.SsoConfigurationRuleViolation;
import com.ats.shared.exception.AuthenticationFailedException;
import com.ats.shared.exception.ExternalServiceException;
import com.ats.shared.security.SecureTokens;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Any OpenID Connect provider that publishes its addresses under {@code /.well-known/openid-configuration}: Keycloak,
 * Azure AD (Entra ID) and Google Workspace. Addresses and keys are read once per issuer.
 */
@Component
public class OidcClient implements EnterpriseIdentityProvider {

    private static final Logger log = LoggerFactory.getLogger(OidcClient.class);
    private static final String DISCOVERY = "/.well-known/openid-configuration";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final Environment environment;
    private final SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
    private final RestClient restClient;
    private final Map<String, Provider> providers = new ConcurrentHashMap<>();

    public OidcClient(Environment environment, ObjectProvider<RestClient.Builder> builder) {
        this.environment = environment;
        requestFactory.setConnectTimeout(TIMEOUT);
        requestFactory.setReadTimeout(TIMEOUT);
        this.restClient = builder.getIfAvailable(RestClient::builder).requestFactory(requestFactory).build();
    }

    private record Provider(Metadata metadata, JwtDecoder decoder) {
    }

    @Override
    public void validate(SsoConfiguration configuration) {
        secret(configuration);
        providers.remove(configuration.getIssuerUri());
        try {
            provider(configuration);
        } catch (ExternalServiceException ex) {
            throw SsoConfigurationRuleViolation.connectionFailed(ex.getMessage());
        }
    }

    @Override
    public URI authorizationUri(SsoConfiguration configuration, SignIn signIn) {
        return UriComponentsBuilder.fromUriString(provider(configuration).metadata().authorizationEndpoint())
                .queryParam("client_id", "{client}")
                .queryParam("redirect_uri", "{redirect}")
                .queryParam("response_type", "code")
                .queryParam("scope", "{scope}")
                .queryParam("state", signIn.state())
                .queryParam("nonce", signIn.nonce())
                .queryParam("code_challenge", SecureTokens.pkceChallenge(signIn.codeVerifier()))
                .queryParam("code_challenge_method", "S256")
                .encode()
                .buildAndExpand(configuration.getClientId(), signIn.redirectUri(),
                        String.join(" ", configuration.getScopes()))
                .toUri();
    }

    @Override
    public EnterpriseIdentity exchange(SsoConfiguration configuration, SignIn signIn, String code) {
        Provider provider = provider(configuration);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", signIn.redirectUri());
        form.add("client_id", configuration.getClientId());
        form.add("code_verifier", signIn.codeVerifier());
        String secret = secret(configuration);
        if (secret != null) {
            form.add("client_secret", secret);
        }
        TokenResponse response;
        try {
            response = restClient.post().uri(provider.metadata().tokenEndpoint())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().body(TokenResponse.class);
        } catch (HttpClientErrorException ex) {
            log.info("Identity provider rejected the sign-in: {} {}", ex.getStatusCode(),
                    ex.getResponseBodyAsString());
            throw new AuthenticationFailedException("The identity provider rejected the sign-in");
        } catch (RestClientException ex) {
            throw unavailable(ex);
        }
        if (response == null || response.idToken() == null) {
            throw new AuthenticationFailedException("The identity provider did not return an ID token");
        }
        return identity(decode(provider, response.idToken()), configuration, signIn);
    }

    private static Jwt decode(Provider provider, String idToken) {
        try {
            return provider.decoder().decode(idToken);
        } catch (BadJwtException ex) {
            log.warn("Rejected ID token: {}", ex.getMessage());
            throw new AuthenticationFailedException("The ID token of the identity provider is invalid");
        } catch (JwtException ex) {
            throw unavailable(ex);
        }
    }

    private static EnterpriseIdentity identity(Jwt token, SsoConfiguration configuration, SignIn signIn) {
        if (!token.getAudience().contains(configuration.getClientId())
                || !SecureTokens.constantTimeEquals(token.getClaimAsString("nonce"), signIn.nonce())) {
            throw new AuthenticationFailedException("The ID token belongs to another sign-in");
        }
        // Only refused when the provider says so: Azure AD does not send this claim
        if ("false".equalsIgnoreCase(String.valueOf(token.getClaims().get("email_verified")))) {
            throw new AuthenticationFailedException("Your company email address is not verified");
        }
        String email = token.getClaimAsString("email");
        if (email == null || email.isBlank()) {
            email = token.getClaimAsString("preferred_username");
        }
        if (email == null || !email.contains("@")) {
            throw new AuthenticationFailedException("The identity provider did not return your email address");
        }
        return new EnterpriseIdentity(token.getSubject(), email.trim());
    }

    private Provider provider(SsoConfiguration configuration) {
        return providers.computeIfAbsent(configuration.getIssuerUri(), this::discover);
    }

    private Provider discover(String issuer) {
        Metadata metadata;
        try {
            metadata = restClient.get().uri(URI.create(issuer + DISCOVERY)).retrieve().body(Metadata.class);
        } catch (RestClientException | IllegalArgumentException ex) {
            log.warn("No OpenID configuration at {}: {}", issuer, ex.getMessage());
            throw new ExternalServiceException("no OpenID configuration at " + issuer + DISCOVERY, ex);
        }
        if (metadata == null || metadata.authorizationEndpoint() == null || metadata.tokenEndpoint() == null
                || metadata.jwksUri() == null || metadata.issuer() == null
                || !issuer.equals(metadata.issuer().replaceAll("/+$", ""))) {
            throw new ExternalServiceException("the OpenID configuration is incomplete or of another issuer", null);
        }
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(metadata.jwksUri())
                .restOperations(new RestTemplate(requestFactory)).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(List.of(new JwtTimestampValidator(),
                new JwtIssuerValidator(metadata.issuer()),
                new JwtClaimValidator<Collection<String>>("aud", audience -> audience != null))));
        return new Provider(metadata, decoder);
    }

    /** Null for a public client, which is protected by PKCE alone. */
    private String secret(SsoConfiguration configuration) {
        String name = configuration.getClientSecretRef();
        if (name == null) {
            return null;
        }
        String secret = environment.getProperty(name);
        if (secret == null || secret.isBlank()) {
            throw SsoConfigurationRuleViolation.secretMissing(name);
        }
        return secret;
    }

    private static ExternalServiceException unavailable(Exception cause) {
        log.warn("Identity provider call failed", cause);
        return new ExternalServiceException("Company sign-in is temporarily unavailable", cause);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Metadata(String issuer, @JsonProperty("authorization_endpoint") String authorizationEndpoint,
                    @JsonProperty("token_endpoint") String tokenEndpoint, @JsonProperty("jwks_uri") String jwksUri) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenResponse(@JsonProperty("id_token") String idToken) {
    }
}
