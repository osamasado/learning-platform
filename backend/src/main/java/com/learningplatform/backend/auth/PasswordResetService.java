package com.learningplatform.backend.auth;

import java.time.Duration;
import java.time.Instant;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * No email delivery exists yet (Phase 8, no SMTP credentials) - same TODO
 * pattern as account activation (issue #23): whoever eventually wires up
 * email is responsible for sending the plaintext token this issues.
 */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final Duration TOKEN_VALIDITY = Duration.ofHours(1);

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Returns the issued plaintext token (or {@code null} if the email
     * doesn't belong to a real account) purely so tests can exercise the
     * full issue-then-redeem flow directly - production code (AuthController)
     * deliberately ignores this return value and sends the exact same 204
     * response either way, so a caller can never learn from the HTTP
     * response alone whether this email has an account (CLAUDE.md §7).
     */
    public String requestReset(String email) {
        return userRepository.findByEmail(email)
                .map(user -> SingleUseTokens.issue(passwordResetTokenRepository, PasswordResetToken::new, user,
                        TOKEN_VALIDITY))
                // TODO(Phase 8): email the token to user.getEmail() - no SMTP credentials exist yet.
                .orElse(null);
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        PasswordResetToken resetToken = SingleUseTokens.verifyAndConsume(passwordResetTokenRepository, token,
                "This password reset link is invalid or has expired.");

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }
}
