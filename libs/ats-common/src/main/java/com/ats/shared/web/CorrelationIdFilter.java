package com.ats.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Takes over the id of the caller, or starts a new one, returns it with the answer and logs the request. The log has the
 * pattern of the path and not the path itself, which may contain a one-time link (NFR-SEC-09).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        ServletException[] failure = new ServletException[1];
        try {
            CorrelationId.run(request.getHeader(CorrelationId.HEADER), () -> {
                response.setHeader(CorrelationId.HEADER, CorrelationId.currentOrNew());
                long start = System.nanoTime();
                try {
                    chain.doFilter(request, response);
                } catch (IOException ex) {
                    throw new UncheckedIOException(ex);
                } catch (ServletException ex) {
                    failure[0] = ex;
                } finally {
                    logRequest(request, response, start);
                }
            });
        } catch (UncheckedIOException ex) {
            throw ex.getCause();
        }
        if (failure[0] != null) {
            throw failure[0];
        }
    }

    /** Health checks are left out. A request that was refused before it reached an endpoint has no pattern. */
    private static void logRequest(HttpServletRequest request, HttpServletResponse response, long start) {
        if (request.getRequestURI().startsWith("/actuator")) {
            return;
        }
        Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        log.info("{} {} {} {}ms", request.getMethod(), pattern == null ? "-" : pattern, response.getStatus(),
                (System.nanoTime() - start) / 1_000_000);
    }
}
