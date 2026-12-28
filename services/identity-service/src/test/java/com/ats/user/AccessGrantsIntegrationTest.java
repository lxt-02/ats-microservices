package com.ats.user;

import com.ats.auth.application.port.out.AccessTokenIssuer;
import com.ats.shared.security.access.AccessGrantsCache;
import com.ats.shared.security.access.Permissions;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Permissions come from the database, are cached, and follow a change of the account without a new sign-in. */
@SpringBootTest(properties = "ats.internal.token=test-internal-token")
@AutoConfigureMockMvc
class AccessGrantsIntegrationTest {

    private static final String SSO = "/api/v1/sso-configurations";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private AccessTokenIssuer tokens;
    @Autowired
    private AccessGrantsCache cache;

    private long admin;
    private long user;

    @BeforeEach
    void setUp() {
        admin = account("grants.admin@example.com", "ADMIN");
        user = account("grants.user@example.com", "RECRUITER");
    }

    @AfterEach
    void tearDown() {
        jdbc.update("DELETE FROM users WHERE email LIKE 'grants.%'");
        cache.evict(admin);
        cache.evict(user);
    }

    @Test
    void everyPermissionInTheCodeIsInTheDatabaseAndSomeRoleHoldsIt() {
        Set<String> code = Arrays.stream(Permissions.class.getFields())
                .filter(field -> Modifier.isStatic(field.getModifiers())).map(java.lang.reflect.Field::getName)
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(code, new TreeSet<>(jdbc.queryForList("SELECT code FROM permissions", String.class)));
        assertEquals(code, new TreeSet<>(
                jdbc.queryForList("SELECT DISTINCT permission_code FROM role_permissions", String.class)));
    }

    /** The token still says RECRUITER: only the current role counts, in both directions. */
    @Test
    void aNewRoleCountsFromTheNextRequestWithTheSameToken() throws Exception {
        String token = tokens.issue(user, List.of("RECRUITER")).token();
        mvc.perform(as(token, get(SSO))).andExpect(status().isForbidden());

        changeRole("ADMIN");
        mvc.perform(as(token, get(SSO))).andExpect(status().isOk());

        changeRole("CANDIDATE");
        mvc.perform(as(token, get(SSO))).andExpect(status().isForbidden());
        mvc.perform(as(token, get("/api/v1/users/" + user))).andExpect(status().isForbidden());
    }

    @Test
    void aTokenThatClaimsAnotherRoleGetsNothingFromIt() throws Exception {
        mvc.perform(as(tokens.issue(user, List.of("ADMIN")).token(), get(SSO))).andExpect(status().isForbidden());
    }

    @Test
    void aLockedOrDeletedAccountIsRefusedAtOnce() throws Exception {
        String token = tokens.issue(user, List.of("RECRUITER")).token();
        String self = "/api/v1/users/" + user;
        mvc.perform(as(token, get(self))).andExpect(status().isOk());

        asAdmin(patch(self + "/status").content("{\"status\":\"LOCKED\"}"));
        mvc.perform(as(token, get(self))).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.result").value("NG"));
        asAdmin(patch(self + "/status").content("{\"status\":\"ACTIVE\"}"));
        mvc.perform(as(token, get(self))).andExpect(status().isOk());

        mvc.perform(as(tokens.issue(admin, List.of("ADMIN")).token(), delete(self)))
                .andExpect(status().isNoContent());
        mvc.perform(as(token, get(self))).andExpect(status().isUnauthorized());
    }

    @Test
    void otherServicesReadTheGrantsOfActiveAccountsWithTheInternalToken() throws Exception {
        String path = "/internal/users/" + user + "/grants";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        String grants = mvc.perform(get(path).header("X-Internal-Token", "test-internal-token"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals(List.of("RECRUITER"), JsonPath.read(grants, "$.roles"));
        assertEquals(new TreeSet<>(jdbc.queryForList(
                        "SELECT permission_code FROM role_permissions WHERE role = 'RECRUITER'", String.class)),
                new TreeSet<>(JsonPath.<List<String>>read(grants, "$.permissions")));

        jdbc.update("UPDATE users SET status = 'LOCKED' WHERE id = ?", user);
        mvc.perform(get(path).header("X-Internal-Token", "test-internal-token")).andExpect(status().isNotFound());
    }

    private void changeRole(String role) throws Exception {
        asAdmin(patch("/api/v1/users/" + user + "/role").content("{\"role\":\"" + role + "\"}"));
    }

    private void asAdmin(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(as(tokens.issue(admin, List.of("ADMIN")).token(), request)).andExpect(status().isOk());
    }

    private static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    private long account(String email, String role) {
        jdbc.update("INSERT INTO users (full_name, email, role, auth_provider, status) VALUES ('Grants', ?, ?, 'LOCAL',"
                + " 'ACTIVE')", email, role);
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }
}
