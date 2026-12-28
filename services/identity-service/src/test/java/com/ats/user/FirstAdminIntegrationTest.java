package com.ats.user;

import com.ats.shared.web.InternalApiClient;
import com.ats.user.application.contract.UserAccountContract;
import com.ats.user.application.response.UserResponse;
import com.ats.user.application.service.FirstAdmin;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(properties = {"ats.first-admin-email=First.Admin@ats.test",
        "spring.datasource.url=jdbc:h2:mem:first_admin;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;INIT=CREATE DOMAIN IF NOT EXISTS TIMESTAMPTZ AS TIMESTAMP WITH TIME ZONE"
                + "\\\\;CREATE DOMAIN IF NOT EXISTS JSONB AS CHARACTER VARYING"})
class FirstAdminIntegrationTest {

    @Autowired
    private UserAccountContract accounts;

    @Autowired
    private FirstAdmin firstAdmin;

    @MockitoBean
    private InternalApiClient coreApi;

    @Test
    void anEmptySystemGetsOneAdminFromTheSettings() {
        firstAdmin.run(null);
        assertEquals(List.of("first.admin@ats.test"),
                accounts.findActiveByRole("ADMIN").stream().map(UserResponse::email).toList());
    }
}
