package com.learningplatform.backend.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

import org.springframework.stereotype.Component;

/**
 * In-memory fixed-window limiter keyed by email, so brute-forcing one account
 * is blunted regardless of how many source IPs an attacker spreads attempts
 * across. Single-instance only (CLAUDE.md §7 asks for login rate-limiting,
 * not necessarily a distributed one) - a horizontally-scaled deployment
 * would need a shared store (e.g. Redis) instead of this in-process map.
 */
@Component
public class LoginRateLimiter {

    private static final int MAX_ATTEMPTS = 5;
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final ConcurrentHashMap<String, Deque<Instant>> attemptsByEmail = new ConcurrentHashMap<>();

    public void checkAllowed(String email) {
        String key = email.toLowerCase();
        Deque<Instant> attempts = attemptsByEmail.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());
        Instant now = Instant.now();

        synchronized (attempts) {
            Instant windowStart = now.minus(WINDOW);
            while (!attempts.isEmpty() && attempts.peekFirst().isBefore(windowStart)) {
                attempts.pollFirst();
            }
            if (attempts.size() >= MAX_ATTEMPTS) {
                throw new TooManyAttemptsException(
                        "Too many login attempts for this account. Try again in a minute.");
            }
            attempts.addLast(now);
        }
    }
}
