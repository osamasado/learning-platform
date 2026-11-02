package com.learningplatform.backend.security;

import java.time.Instant;

/**
 * Shared across test packages (auth, me, security) that all need to persist
 * a minimally-valid User - this exact field set was duplicated across
 * several test classes before being pulled out here.
 */
public final class TestUsers {

    private TestUsers() {
    }

    public static User build(String email, String passwordHash, String role, String status) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordHash);
        user.setFullName("Test User");
        user.setRole(role);
        user.setStatus(status);
        user.setLocale("en");
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return user;
    }
}
