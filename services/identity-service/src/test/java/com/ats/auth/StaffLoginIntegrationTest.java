package com.ats.auth;

import com.ats.auth.application.port.out.AccessTokenIssuer;
import com.ats.auth.support.FakeIdentityProvider;
import com.ats.shared.security.SecureTokens;
import com.ats.shared.web.InternalApiClient;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** UC-00.1 Login via Enterprise SSO and UC-04.1 Configure SSO, against an identity provider on localhost. */
@SpringBootTest(properties = "ATS_SSO_TEST_SECRET=the-secret")
@AutoConfigureMockMvc
class StaffLoginIntegrationTest {

    private static final String RECRUITER = "sso.recruiter@ats.test";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AccessTokenIssuer tokens;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private InternalApiClient coreApi;

    private FakeIdentityProvider provider;
    private long configuration;

    private record Browser(Cookie cookie, String state, String nonce, String challenge) {
    }

    @BeforeEach
    void setUp() throws Exception {
        jdbc.update("INSERT INTO users (id, full_name, email, role, auth_provider, status) OVERRIDING SYSTEM VALUE"
                + " SELECT 999, 'Test Admin', 'test.admin@example.com', 'ADMIN', 'LOCAL', 'ACTIVE'"
                + " WHERE NOT EXISTS (SELECT 1 FROM users WHERE id = 999)");
        provider = new FakeIdentityProvider();
        configuration = ((Number) JsonPath.read(configure("KEYCLOAK", provider.issuer(), "ATS_SSO_TEST_SECRET")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.data.id"))
                .longValue();
        account(RECRUITER, "RECRUITER", "ACTIVE", null);
    }

    @AfterEach
    void tearDown() throws Exception {
        provider.close();
        mvc.perform(asAdmin(delete("/api/v1/sso-configurations/" + configuration)));
        jdbc.update("DELETE FROM refresh_tokens");
        jdbc.update("DELETE FROM users WHERE email LIKE 'sso.%'");
    }

    @Test
    void anInternalUserSignsInWithTheCompanyAccount() throws Exception {
        mvc.perform(get("/api/v1/auth/sso/options")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].provider", hasItem("KEYCLOAK")))
                .andExpect(jsonPath("$.data[0].issuerUri").doesNotExist());

        Browser browser = start();
        provider.claims = provider.idToken("ats", browser.nonce(), "subject-1", "SSO.Recruiter@ats.test").build();
        finish(browser, browser.state()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.role").value("RECRUITER"))
                .andExpect(jsonPath("$.data.user.authProvider").value("KEYCLOAK"))
                // NFR-SEC-01: 30 minutes without activity
                .andExpect(jsonPath("$.data.tokens.refreshExpiresInSeconds").value(1800));
        assertEquals("the-secret", provider.tokenRequest.get("client_secret"));
        assertEquals(browser.challenge(), SecureTokens.pkceChallenge(provider.tokenRequest.get("code_verifier")));

        // From now on the account is known by its subject, even after the address has changed
        browser = start();
        provider.claims = provider.idToken("ats", browser.nonce(), "subject-1", "sso.renamed@ats.test").build();
        finish(browser, browser.state()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.email").value(RECRUITER));

        // Somebody else who got the address later
        browser = start();
        provider.claims = provider.idToken("ats", browser.nonce(), "subject-2", RECRUITER).build();
        finish(browser, browser.state()).andExpect(status().isForbidden());
    }

    /** UC-00.1, 5a. */
    @Test
    void withoutAnActiveInternalAccountAccessIsDeniedAndNothingIsCreated() throws Exception {
        account("sso.candidate@ats.test", "CANDIDATE", "ACTIVE", null);
        account("sso.locked@ats.test", "RECRUITER", "LOCKED", null);
        int users = jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        for (String email : List.of("sso.candidate@ats.test", "sso.locked@ats.test", "sso.unknown@ats.test")) {
            Browser browser = start();
            provider.claims = provider.idToken("ats", browser.nonce(), "x-" + email, email).build();
            finish(browser, browser.state()).andExpect(status().isForbidden());
        }
        assertEquals(users, jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class));
    }

    @Test
    void anAdminWithAPasswordKeepsIt() throws Exception {
        account("sso.admin@ats.test", "ADMIN", "ACTIVE", "$2a$04$hash");
        Browser browser = start();
        provider.claims = provider.idToken("ats", browser.nonce(), "admin", "sso.admin@ats.test").build();
        finish(browser, browser.state()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.authProvider").value("LOCAL"));
    }

    @Test
    void aTokenOrAnswerOfAnotherSignInIsRefused() throws Exception {
        Browser browser = start();
        provider.claims = provider.idToken("ats", browser.nonce(), "s", RECRUITER).build();
        finish(browser, "another-state").andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/sso/callback").param("code", "c").param("state", browser.state()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/sso/callback").param("error", "access_denied").cookie(browser.cookie()))
                .andExpect(status().isUnauthorized());

        for (var wrong : List.of(provider.idToken("other-app", browser.nonce(), "s", RECRUITER),
                provider.idToken("ats", "other-nonce", "s", RECRUITER),
                provider.idToken("ats", browser.nonce(), "s", RECRUITER).issuer("http://127.0.0.1:1"),
                provider.idToken("ats", browser.nonce(), "s", RECRUITER).claim("email_verified", false),
                provider.idToken("ats", browser.nonce(), "s", RECRUITER).expirationTime(new Date(0)))) {
            provider.claims = wrong.build();
            finish(browser, browser.state()).andExpect(status().isUnauthorized());
        }
    }

    /** UC-04.1, step 3. */
    @Test
    void aConfigurationIsCheckedBeforeItIsSaved() throws Exception {
        configure("AZURE_AD", "http://127.0.0.1:1", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.data.rule").value("SSO_R4"));
        configure("AZURE_AD", "http://login.example.com", null).andExpect(jsonPath("$.data.rule").value("SSO_R3"));
        configure("AZURE_AD", provider.issuer(), "the-secret-itself")
                .andExpect(jsonPath("$.data.rule").value("SSO_R2"));
        configure("AZURE_AD", provider.issuer(), "ATS_SSO_MISSING").andExpect(jsonPath("$.data.rule").value("SSO_R5"));
        mvc.perform(asAdmin(get("/api/v1/sso-configurations"))).andExpect(jsonPath("$.data.length()").value(1));
    }

    /** NFR-SEC-03. */
    @Test
    void adminsAreToldOnceAboutManyFailedLoginsFromOneAddress() throws Exception {
        for (int i = 0; i < 12; i++) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .header("X-Forwarded-For", "203.0.113.9")
                            .content("{\"email\": \"sso.nobody%d@ats.test\", \"password\": \"Wrong-1!\"}".formatted(i)))
                    .andExpect(status().isUnauthorized());
        }
        List<Map<String, Object>> events = jdbc.queryForList(
                "SELECT record_key FROM outbox_events WHERE event_type = 'RepeatedLoginFailures'");
        assertEquals(1, events.size());
        assertEquals("login-203.0.113.9", events.getFirst().get("record_key"));
    }

    private Browser start() throws Exception {
        MockHttpServletResponse response = mvc.perform(get("/api/v1/auth/sso/" + configuration + "/authorize"))
                .andExpect(status().isFound()).andReturn().getResponse();
        var query = UriComponentsBuilder.fromUriString(response.getHeader(HttpHeaders.LOCATION)).build()
                .getQueryParams();
        assertEquals("ats", query.getFirst("client_id"));
        return new Browser(response.getCookie("ATS_SSO"), query.getFirst("state"), query.getFirst("nonce"),
                query.getFirst("code_challenge"));
    }

    private ResultActions finish(Browser browser, String state) throws Exception {
        return mvc.perform(get("/api/v1/auth/sso/callback").param("code", "the-code").param("state", state)
                .cookie(browser.cookie()));
    }

    private ResultActions configure(String type, String issuer, String secret) throws Exception {
        return mvc.perform(asAdmin(post("/api/v1/sso-configurations")).content("""
                {"providerType": "%s", "clientId": "ats", "issuerUri": "%s", "clientSecretRef": %s}
                """.formatted(type, issuer, secret == null ? null : '"' + secret + '"')));
    }

    private void account(String email, String role, String status, String passwordHash) {
        jdbc.update("""
                INSERT INTO users (full_name, email, password_hash, role, auth_provider, status)
                VALUES ('Sso User', ?, ?, ?, 'LOCAL', ?)""", email, passwordHash, role, status);
    }

    private MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
        return request.contentType(MediaType.APPLICATION_JSON).header(HttpHeaders.AUTHORIZATION,
                "Bearer " + tokens.issue(999L, List.of("ADMIN")).token());
    }
}
