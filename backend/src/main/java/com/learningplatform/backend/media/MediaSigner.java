package com.learningplatform.backend.media;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * HMAC-SHA256 signatures over {@code assetId:expiresAt}. The secret comes from
 * {@code app.media.signing-secret} (environment-supplied, at least 32 characters). When it is blank
 * (local development and tests) a random per-process key is used, so signed URLs simply stop working
 * after a restart; the production profile has no default and refuses to start without the variable.
 */
@Component
public class MediaSigner {

    private static final Logger log = LoggerFactory.getLogger(MediaSigner.class);
    private static final String ALGORITHM = "HmacSHA256";
    private static final int MIN_SECRET_LENGTH = 32;

    private final byte[] key;

    public MediaSigner(@Value("${app.media.signing-secret:}") String secret) {
        if (secret == null || secret.isBlank()) {
            log.warn("app.media.signing-secret is not set: using a random per-process key. "
                    + "Signed media URLs will not survive a restart. Set it in any shared environment.");
            key = new byte[32];
            new SecureRandom().nextBytes(key);
        } else if (secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException(
                    "app.media.signing-secret must be at least " + MIN_SECRET_LENGTH + " characters long.");
        } else {
            key = secret.getBytes(StandardCharsets.UTF_8);
        }
    }

    public String sign(UUID assetId, long expiresAtEpochSeconds) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(key, ALGORITHM));
            byte[] signature = mac.doFinal((assetId + ":" + expiresAtEpochSeconds).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(signature);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not compute media signature.", e);
        }
    }

    /** True only for an unexpired timestamp with a matching signature (constant-time comparison). */
    public boolean verify(UUID assetId, long expiresAtEpochSeconds, String signature, Instant now) {
        if (signature == null || now.getEpochSecond() > expiresAtEpochSeconds) {
            return false;
        }
        byte[] expected = sign(assetId, expiresAtEpochSeconds).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, signature.getBytes(StandardCharsets.UTF_8));
    }
}
