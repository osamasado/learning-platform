package com.learningplatform.backend.media;

import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.learningplatform.backend.auth.TooManyAttemptsException;

/**
 * In-memory fixed-window limiter keyed by user (CLAUDE.md section 7: rate-limit uploads). Same
 * single-instance caveat as the login limiter: a scaled-out deployment needs a shared store.
 */
@Component
public class MediaUploadRateLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final int maxUploadsPerWindow;
    private final ConcurrentHashMap<String, Deque<Instant>> uploadsByUser = new ConcurrentHashMap<>();

    public MediaUploadRateLimiter(@Value("${app.media.upload-rate-limit-per-minute:10}") int maxUploadsPerWindow) {
        this.maxUploadsPerWindow = maxUploadsPerWindow;
    }

    public void checkAllowed(String userKey) {
        Deque<Instant> uploads = uploadsByUser.computeIfAbsent(userKey, k -> new ConcurrentLinkedDeque<>());
        Instant now = Instant.now();

        synchronized (uploads) {
            Instant windowStart = now.minus(WINDOW);
            while (!uploads.isEmpty() && uploads.peekFirst().isBefore(windowStart)) {
                uploads.pollFirst();
            }
            if (uploads.size() >= maxUploadsPerWindow) {
                throw new TooManyAttemptsException("Too many uploads. Try again in a minute.");
            }
            uploads.addLast(now);
        }
    }
}
