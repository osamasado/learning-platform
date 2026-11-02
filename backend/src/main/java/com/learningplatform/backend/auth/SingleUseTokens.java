package com.learningplatform.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.function.Supplier;

import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.security.User;

/**
 * Issue/verify lifecycle shared by {@code ActivationService} and
 * {@code PasswordResetService}: generate a random token, persist only its
 * hash, and later look it up by that same hash, rejecting it unless it's
 * unused and unexpired.
 */
final class SingleUseTokens {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private SingleUseTokens() {
    }

    static <T extends SingleUseToken> String issue(SingleUseTokenRepository<T> repository, Supplier<T> factory,
            User user, Duration validity) {
        String token = generate();

        T entity = factory.get();
        entity.setUser(user);
        entity.setTokenHash(hash(token));
        entity.setExpiresAt(Instant.now().plus(validity));
        entity.setCreatedAt(Instant.now());
        repository.save(entity);

        return token;
    }

    static <T extends SingleUseToken> T verifyAndConsume(SingleUseTokenRepository<T> repository, String token,
            String invalidMessage) {
        T entity = repository.findByTokenHash(hash(token))
                .filter(t -> t.getUsedAt() == null)
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new InvalidRequestException(invalidMessage));

        entity.setUsedAt(Instant.now());
        repository.save(entity);

        return entity;
    }

    private static String generate() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Tokens are high-entropy random strings, not low-entropy user secrets,
     * so a fast hash (unlike passwords, which use Argon2id) is appropriate -
     * this only needs to prevent a stolen DB row from being used directly.
     *
     * <p>Package-private (not private) so tests in this package can hash a
     * raw token directly, for constructing an already-expired token row.
     */
    static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
