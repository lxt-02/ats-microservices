package com.ats.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.UUID;
import java.util.regex.Pattern;

/** One line per request, and the id that all services write in their logs for it (NFR-QA-11). */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLog implements WebFilter {

    static final String CORRELATION_ID = "X-Correlation-Id";
    private static final Logger log = LoggerFactory.getLogger(RequestLog.class);
    private static final Pattern VALID_ID = Pattern.compile("[A-Za-z0-9-]{8,64}");
    /** NFR-SEC-09: one-time links never appear in logs. */
    private static final Pattern ONE_TIME_LINK = Pattern.compile(
            "^(/api/v1/public/(?:offers|offer-approvals|interview-bookings|personal-data|hm-actions|job-alerts|cv-files)/).*");

    private final Callers callers;

    public RequestLog(Callers callers) {
        this.callers = callers;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String sent = exchange.getRequest().getHeaders().getFirst(CORRELATION_ID);
        String id = sent != null && VALID_ID.matcher(sent).matches() ? sent : UUID.randomUUID().toString();
        ServerWebExchange identified = exchange.mutate()
                .request(request -> request.headers(headers -> headers.set(CORRELATION_ID, id))).build();
        exchange.getResponse().beforeCommit(() -> Mono.fromRunnable(() ->
                exchange.getResponse().getHeaders().set(CORRELATION_ID, id)));
        long start = System.nanoTime();
        return chain.filter(identified).doFinally(end -> write(exchange, id, start));
    }

    private void write(ServerWebExchange exchange, String id, long start) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getRawPath();
        if (path.startsWith("/actuator")) {
            return;
        }
        HttpStatusCode status = exchange.getResponse().getStatusCode();
        log.info("[{}] {} {} {} {} {}ms", id, callers.address(exchange), request.getMethod(),
                ONE_TIME_LINK.matcher(path).replaceFirst("$1***"), status == null ? "-" : status.value(),
                (System.nanoTime() - start) / 1_000_000);
    }
}
