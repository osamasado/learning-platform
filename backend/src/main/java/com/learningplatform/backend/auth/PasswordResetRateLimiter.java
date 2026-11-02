package com.learningplatform.backend.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

import org.springframework.stereotype.Component;

/**
 * Same in-memory, per-email, fixed-window shape as {@link LoginRateLimiter}
 * - kept as a separate bucket rather than sharing one, so a string of failed
 * login attempts for an email doesn't also block that same user from
 * requesting a password reset right when they'd want to.
 */
@Component
public class PasswordResetRateLimiter {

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
                        "Too many password reset requests for this account. Try again in a minute.");
            }
            attempts.addLast(now);
        }
    }
}
