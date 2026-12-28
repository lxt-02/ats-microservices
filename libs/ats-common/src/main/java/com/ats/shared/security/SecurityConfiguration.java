package com.ats.shared.security;

import com.ats.shared.security.access.AccessGrantsReader;
import com.ats.shared.security.jwt.AuthSecurityProperties;
import com.ats.shared.security.jwt.JwtAuthenticationFilter;
import com.ats.shared.security.jwt.JwtVerifier;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * Spring Security of every service. The chain decides who the caller is; which permission an endpoint needs stands on its
 * controller ({@link com.ats.shared.security.access.RequiresPermission}). {@code /internal/**} has its own token
 * ({@link com.ats.shared.web.InternalApiInterceptor}). There is no CSRF token because no cookie signs a request in.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfiguration {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtVerifier jwtVerifier, AccessGrantsReader grants,
                                            AuthSecurityProperties properties, ObjectMapper json) throws Exception {
        SecurityErrors errors = new SecurityErrors(json);
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((request, response, ex) ->
                                errors.write(response, HttpStatus.UNAUTHORIZED, "Authentication is required"))
                        .accessDeniedHandler((request, response, ex) ->
                                errors.write(response, HttpStatus.FORBIDDEN, ex.getMessage())))
                .addFilterBefore(new JwtAuthenticationFilter(jwtVerifier, grants, properties, errors),
                        AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.ASYNC).permitAll()
                        .requestMatchers(request -> !properties.needsToken(path(request))).permitAll()
                        .anyRequest().authenticated())
                .build();
    }

    private static String path(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
