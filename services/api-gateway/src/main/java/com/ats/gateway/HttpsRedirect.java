package com.ats.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;

/** With HTTPS on (NFR-SEC-06), plain HTTP only sends the browser on. */
@Component
@Profile("tls")
public class HttpsRedirect implements SmartLifecycle {

    private final int port;
    private volatile DisposableServer server;

    public HttpsRedirect(@Value("${ats.gateway.redirect-port}") int port) {
        this.port = port;
    }

    @Override
    public void start() {
        server = HttpServer.create().port(port).handle((request, response) -> {
            String host = request.requestHeaders().get(HttpHeaders.HOST, "").replaceFirst(":\\d+$", "");
            return response.status(301).header(HttpHeaders.LOCATION, "https://" + host + request.uri()).send();
        }).bindNow();
    }

    @Override
    public void stop() {
        server.disposeNow();
        server = null;
    }

    @Override
    public boolean isRunning() {
        return server != null;
    }
}
