package com.ats.shared.feign;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Sends the access token of the user on to the other service, so that its audit log names the person and not only the
 * service. Scheduled jobs, events and background work have no user and send none.
 */
class AccessTokenPropagation implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate request) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            String authorization = attributes.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
            if (authorization != null) {
                request.header(HttpHeaders.AUTHORIZATION, authorization);
            }
        }
    }
}
