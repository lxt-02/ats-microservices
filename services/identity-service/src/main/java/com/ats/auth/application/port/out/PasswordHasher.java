package com.ats.auth.application.port.out;

/** One-way password hashing (BCrypt, NFR-SEC-02). */
public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String hash);
}
