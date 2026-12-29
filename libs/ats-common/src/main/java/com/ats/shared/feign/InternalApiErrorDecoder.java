package com.ats.shared.feign;

import com.ats.shared.exception.ConflictException;
import com.ats.shared.exception.ExternalServiceException;
import com.ats.shared.exception.ResourceNotFoundException;
import feign.Response;
import feign.codec.ErrorDecoder;
import org.springframework.security.access.AccessDeniedException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;

/** The errors of another service come back as the exceptions they were there. */
class InternalApiErrorDecoder implements ErrorDecoder {

    private final ObjectMapper json;

    InternalApiErrorDecoder(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public Exception decode(String method, Response response) {
        return switch (response.status()) {
            case 404 -> new ResourceNotFoundException(message(response));
            case 403 -> new AccessDeniedException(message(response));
            case 409 -> new ConflictException(message(response));
            default -> new ExternalServiceException(response.request().requestTemplate().feignTarget().name()
                    + " refused the call", new IllegalStateException(method + ": " + response.status()));
        };
    }

    private String message(Response response) {
        String fallback = "Status " + response.status();
        if (response.body() == null) {
            return fallback;
        }
        try (InputStream body = response.body().asInputStream()) {
            JsonNode message = json.readTree(body).path("message");
            return message.isString() ? message.stringValue() : fallback;
        } catch (IOException | RuntimeException unreadable) {
            return fallback;
        }
    }
}
