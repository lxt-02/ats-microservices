package com.ats.shared.web;

import com.ats.shared.exception.AuthenticationFailedException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Lets only other ATS services call {@code /internal/**}: they send the shared secret in {@link #HEADER}. */
public class InternalApiInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-Internal-Token";

    private final byte[] expected;

    public InternalApiInterceptor(String token) {
        this.expected = token == null ? new byte[0] : token.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String actual = request.getHeader(HEADER);
        if (expected.length == 0 || actual == null
                || !MessageDigest.isEqual(expected, actual.getBytes(StandardCharsets.UTF_8))) {
            throw new AuthenticationFailedException("Internal authentication is required");
        }
        return true;
    }
}
