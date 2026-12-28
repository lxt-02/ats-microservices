package com.ats.shared.web;

import com.ats.shared.security.CurrentUser;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * NFR-QA-04: an OpenAPI document per service, generated from its controllers. The gateway shows all of them at
 * {@code /swagger-ui/index.html}.
 */
@Configuration(proxyBeanMethods = false)
public class ApiDocumentation {

    static {
        // Comes from the access token, not from the request
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(CurrentUser.class);
    }

    @Bean
    OpenAPI openApi(@Value("${spring.application.name}") String service) {
        return new OpenAPI().info(new Info().title("ATS " + service).version("v1"))
                .components(new Components().addSecuritySchemes("token", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                        .description("The accessToken of a login")))
                .addSecurityItem(new SecurityRequirement().addList("token"));
    }
}
