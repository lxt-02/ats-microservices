package com.ats.shared.security.access;

import com.ats.shared.security.jwt.AuthSecurityProperties;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;

/** Stops the start when somebody forgot {@link RequiresPermission} on an endpoint that is not public. */
@Component
public class PermissionCoverageCheck implements SmartInitializingSingleton {

    private final RequestMappingHandlerMapping endpoints;
    private final AuthSecurityProperties properties;

    public PermissionCoverageCheck(@Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping endpoints,
                                   AuthSecurityProperties properties) {
        this.endpoints = endpoints;
        this.properties = properties;
    }

    @Override
    public void afterSingletonsInstantiated() {
        List<String> unguarded = endpoints.getHandlerMethods().entrySet().stream()
                .filter(entry -> PermissionInterceptor.rule(entry.getValue()) == null)
                .filter(entry -> entry.getKey().getPatternValues().stream().anyMatch(properties::needsToken))
                .map(entry -> entry.getKey().toString())
                .toList();
        if (!unguarded.isEmpty()) {
            throw new IllegalStateException("Endpoints without @RequiresPermission: " + unguarded);
        }
    }
}
