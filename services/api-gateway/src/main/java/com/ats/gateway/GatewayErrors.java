package com.ats.gateway;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponse;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Answers of the gateway itself, in the same envelope as those of the services. */
@Component
@Order(-2)
public class GatewayErrors implements WebExceptionHandler {

    /** Metadata of a route: what to tell a caller who has reached its limit. */
    static final String LIMIT_MESSAGE = "limit-message";
    private static final Logger log = LoggerFactory.getLogger(GatewayErrors.class);

    private final ObjectMapper json;

    public GatewayErrors(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable error) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(error);
        }
        if (error instanceof HttpClientErrorException.TooManyRequests) {
            return tooManyRequests(exchange);
        }
        HttpStatusCode status = error instanceof ConnectException || error instanceof UnknownHostException
                ? HttpStatus.SERVICE_UNAVAILABLE
                : error instanceof ErrorResponse response ? response.getStatusCode()
                : HttpStatus.INTERNAL_SERVER_ERROR;
        if (status.is5xxServerError()) {
            log.error("{} for {}", status.value(), route(exchange), error);
        }
        return write(exchange, status, switch (status.value()) {
            case 404 -> "Not found";
            case 503, 504 -> "Service is temporarily unavailable. Please try again later.";
            default -> status.is4xxClientError() ? "The request is invalid" : "Internal server error";
        }, null);
    }

    /** The headers X-RateLimit-* are already there; Retry-After follows from them. */
    private Mono<Void> tooManyRequests(ServerWebExchange exchange) {
        HttpHeaders headers = exchange.getResponse().getHeaders();
        long missing = number(headers, RedisRateLimiter.REQUESTED_TOKENS_HEADER)
                - number(headers, RedisRateLimiter.REMAINING_HEADER);
        long seconds = Math.max(1, Math.ceilDiv(missing,
                Math.max(1, number(headers, RedisRateLimiter.REPLENISH_RATE_HEADER))));
        headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(seconds));
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        Object message = route == null ? null : route.getMetadata().get(LIMIT_MESSAGE);
        return write(exchange, HttpStatus.TOO_MANY_REQUESTS,
                message == null ? "Too many requests. Please try again later." : message.toString(),
                Map.of("retryAfterSeconds", seconds));
    }

    private Mono<Void> write(ServerWebExchange exchange, HttpStatusCode status, String message, Object data) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("result", "NG");
        body.put("code", status.value());
        body.put("message", message);
        if (data != null) {
            body.put("data", data);
        }
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return response.writeWith(Mono.fromSupplier(() -> response.bufferFactory().wrap(json.writeValueAsBytes(body))));
    }

    private static long number(HttpHeaders headers, String name) {
        String value = headers.getFirst(name);
        return value == null ? 0 : Long.parseLong(value);
    }

    private static String route(ServerWebExchange exchange) {
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        return route == null ? "no route" : route.getId();
    }
}
