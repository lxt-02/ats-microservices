package com.ats.gateway;

import org.springframework.cloud.gateway.filter.headers.HttpHeadersFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

/**
 * Tells the services the address of the caller (audit log, watch for failed sign-ins) and the public host. What the
 * caller has written in these headers never reaches them, unless one of our own proxies did.
 */
@Component
public class ForwardedHeaders implements HttpHeadersFilter, Ordered {

    private static final String FOR = "X-Forwarded-For";
    private static final String HOST = "X-Forwarded-Host";
    private static final String PROTO = "X-Forwarded-Proto";

    private final Callers callers;

    public ForwardedHeaders(Callers callers) {
        this.callers = callers;
    }

    @Override
    public HttpHeaders filter(HttpHeaders input, ServerWebExchange exchange) {
        ServerHttpRequest request = exchange.getRequest();
        HttpHeaders headers = new HttpHeaders();
        headers.addAll(input);
        headers.set(FOR, callers.address(exchange));
        headers.set(HOST, fromProxy(request, HOST, request.getHeaders().getFirst(HttpHeaders.HOST)));
        headers.set(PROTO, fromProxy(request, PROTO, request.getURI().getScheme()));
        return headers;
    }

    private String fromProxy(ServerHttpRequest request, String header, String own) {
        String sent = callers.behindProxy() ? request.getHeaders().getFirst(header) : null;
        return sent == null ? own : sent;
    }

    /** After the gateway's own filter, which removes these headers. */
    @Override
    public int getOrder() {
        return LOWEST_PRECEDENCE;
    }
}
