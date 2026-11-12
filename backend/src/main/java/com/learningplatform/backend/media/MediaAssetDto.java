package com.learningplatform.backend.media;

import java.time.Instant;
import java.util.UUID;

public record MediaAssetDto(UUID id, String originalFilename, String contentType, long sizeBytes, Instant createdAt) {
}
