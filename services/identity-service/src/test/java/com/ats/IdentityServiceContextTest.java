package com.ats;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The service starts on its own database (Flyway migrations, MyBatis mappers) and protects its endpoints. */
@SpringBootTest
@AutoConfigureMockMvc
class IdentityServiceContextTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void startsWithItsOwnSchema() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM users", Long.class)).isNotNull();
    }

    @Test
    void publicApiRequiresAnAccessToken() throws Exception {
        mvc.perform(get("/api/v1/users")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.result").value("NG"));
    }

}
