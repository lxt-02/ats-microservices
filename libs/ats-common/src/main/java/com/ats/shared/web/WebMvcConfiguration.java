package com.ats.shared.web;

import com.ats.shared.security.access.PermissionInterceptor;
import com.ats.shared.security.jwt.AuthSecurityProperties;
import com.ats.shared.security.jwt.JwtVerifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration(proxyBeanMethods = false)
public class WebMvcConfiguration implements WebMvcConfigurer {

    private final AuthSecurityProperties securityProperties;
    private final String internalToken;
    private final JwtVerifier jwtVerifier;

    public WebMvcConfiguration(AuthSecurityProperties securityProperties,
                               @Value("${ats.internal.token:}") String internalToken, JwtVerifier jwtVerifier) {
        this.jwtVerifier = jwtVerifier;
        this.securityProperties = securityProperties;
        this.internalToken = internalToken;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new CurrentUserArgumentResolver());
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new PermissionInterceptor(securityProperties));
        registry.addInterceptor(new InternalApiInterceptor(internalToken, jwtVerifier)).addPathPatterns("/internal/**");
    }
}
