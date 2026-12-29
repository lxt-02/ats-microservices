package com.ats.shared.feign;

import com.ats.shared.exception.ExternalServiceException;
import feign.Client;
import feign.Request;
import feign.Response;

import java.io.IOException;

/** A service that does not answer is reported like one that answers with an error. */
class InternalHttpClient implements Client {

    private final Client http;

    InternalHttpClient(Client http) {
        this.http = http;
    }

    @Override
    public Response execute(Request request, Request.Options options) {
        String service = request.requestTemplate().feignTarget().name();
        try {
            return http.execute(request, options);
        } catch (IOException ex) {
            throw new ExternalServiceException(service + " is unavailable", ex);
        }
    }
}
