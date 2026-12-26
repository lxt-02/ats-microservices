package com.ats.shared.web;

import com.ats.shared.exception.ConflictException;
import com.ats.shared.exception.ExternalServiceException;
import com.ats.shared.exception.ResourceNotFoundException;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Optional;

/** Calls {@code /internal/**} of another service. Its errors come back as the exceptions they were there. */
public class InternalApiClient {

    private final RestClient client;
    private final String service;

    public InternalApiClient(RestClient.Builder builder, String service, String url, String token) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.service = service;
        this.client = builder.clone().baseUrl(url)
                .requestFactory(requestFactory)
                .defaultHeader(InternalApiInterceptor.HEADER, token)
                .requestInterceptor((request, body, execution) -> {
                    request.getHeaders().set(CorrelationId.HEADER, CorrelationId.currentOrNew());
                    return execution.execute(request, body);
                })
                .build();
    }

    public <T> T get(Class<T> type, String path, Object... variables) {
        return call(HttpMethod.GET, null, type, path, variables);
    }

    public <T> T post(Object body, Class<T> type, String path, Object... variables) {
        return call(HttpMethod.POST, body, type, path, variables);
    }

    /** Empty when the record is unknown or there is nothing to answer (404, 204). */
    public <T> Optional<T> find(Class<T> type, String path, Object... variables) {
        try {
            return Optional.ofNullable(get(type, path, variables));
        } catch (ResourceNotFoundException ex) {
            return Optional.empty();
        }
    }

    private <T> T call(HttpMethod method, Object body, Class<T> type, String path, Object... variables) {
        try {
            RestClient.RequestBodySpec request = client.method(method).uri(path, variables);
            if (body != null) {
                request.body(body);
            }
            return request.retrieve().body(type);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException(message(ex));
        } catch (HttpClientErrorException.Forbidden ex) {
            throw new AccessDeniedException(message(ex));
        } catch (HttpClientErrorException.Conflict ex) {
            throw new ConflictException(message(ex));
        } catch (RestClientException ex) {
            throw new ExternalServiceException(service + " is unavailable or refused the call", ex);
        }
    }

    private static String message(HttpClientErrorException ex) {
        ErrorBody body = null;
        try {
            body = ex.getResponseBodyAs(ErrorBody.class);
        } catch (RuntimeException unreadable) {
            // fall through to the status text
        }
        return body == null || body.message() == null ? ex.getStatusText() : body.message();
    }

    private record ErrorBody(String message) {
    }
}
