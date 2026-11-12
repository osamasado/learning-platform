package com.learningplatform.backend.media;

import java.time.Instant;

/** {@code url} is a path relative to the API base (for example {@code /media/{id}/content?...}). */
public record SignedUrlDto(String url, Instant expiresAt) {
}
