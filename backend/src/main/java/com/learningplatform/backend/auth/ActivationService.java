package com.learningplatform.backend.auth;

import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

import lombok.RequiredArgsConstructor;

/**
 * Issuing a token (e.g. right after an admin creates a teacher/student
 * account, issue #7/Phase 3) isn't wired up to anything yet - no account
 * creation flow exists. This builds the token model and verification side;
 * {@link #issueToken} is what that future flow will call. No email delivery
 * exists yet either (Phase 8, no SMTP credentials) - whatever calls
 * issueToken is responsible for getting the plaintext token to the user by
 * some other TODO means for now.
 */
@Service
@RequiredArgsConstructor
public class ActivationService {

    private static final Duration TOKEN_VALIDITY = Duration.ofHours(24);

    private final UserRepository userRepository;
    private final ActivationTokenRepository activationTokenRepository;

    public String issueToken(User user) {
        String token = SecureTokens.generate();

        ActivationToken activationToken = new ActivationToken();
        activationToken.setUser(user);
        activationToken.setTokenHash(SecureTokens.hash(token));
        activationToken.setExpiresAt(Instant.now().plus(TOKEN_VALIDITY));
        activationToken.setCreatedAt(Instant.now());
        activationTokenRepository.save(activationToken);

        return token;
    }

    @Transactional
    public void activate(String token) {
        ActivationToken activationToken = activationTokenRepository.findByTokenHash(SecureTokens.hash(token))
                .filter(t -> t.getUsedAt() == null)
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new InvalidRequestException("This activation link is invalid or has expired."));

        activationToken.setUsedAt(Instant.now());
        activationTokenRepository.save(activationToken);

        User user = activationToken.getUser();
        user.setStatus(UserStatus.ACTIVE);
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }
}
