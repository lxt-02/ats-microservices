package com.ats.gateway;

import org.springframework.cloud.gateway.handler.predicate.AbstractRoutePredicateFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import java.util.function.Predicate;

/** {@code Partner=}: the request has the API key of a partner. */
@Component
public class PartnerRoutePredicateFactory extends AbstractRoutePredicateFactory<Object> {

    private final Callers callers;

    public PartnerRoutePredicateFactory(Callers callers) {
        super(Object.class);
        this.callers = callers;
    }

    @Override
    public Predicate<ServerWebExchange> apply(Object config) {
        return exchange -> callers.partner(exchange).isPresent();
    }
}
