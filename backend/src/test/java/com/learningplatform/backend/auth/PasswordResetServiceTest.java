package com.learningplatform.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class PasswordResetServiceTest {

    @Autowired
    private PasswordResetService passwordResetService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User persistActiveUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("old-password"));
        user.setFullName("Test User");
        user.setRole(Role.STUDENT);
        user.setStatus(UserStatus.ACTIVE);
        user.setLocale("en");
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return userRepository.save(user);
    }

    @Test
    void requestResetForUnknownEmailReturnsNullAndDoesNothing() {
        String token = passwordResetService.requestReset("does-not-exist@example.com");

        assertThat(token).isNull();
        assertThat(passwordResetTokenRepository.findAll()).isEmpty();
    }

    @Test
    void requestResetForKnownEmailIssuesAToken() {
        persistActiveUser("has-account@example.com");

        String token = passwordResetService.requestReset("has-account@example.com");

        assertThat(token).isNotNull();
        assertThat(passwordResetTokenRepository.findAll()).hasSize(1);
    }

    @Test
    void resetPasswordWithValidTokenChangesPasswordHash() {
        User user = persistActiveUser("reset-me@example.com");
        String token = passwordResetService.requestReset(user.getEmail());

        passwordResetService.resetPassword(token, "brand-new-password");

        User reloaded = userRepository.findById(user.getId()).orElseThrow();
        assertThat(passwordEncoder.matches("brand-new-password", reloaded.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches("old-password", reloaded.getPasswordHash())).isFalse();
    }

    @Test
    void resetPasswordWithUnknownTokenThrows() {
        assertThatThrownBy(() -> passwordResetService.resetPassword("not-a-real-token", "brand-new-password"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void resetPasswordWithAlreadyUsedTokenThrows() {
        User user = persistActiveUser("reuse-reset-token@example.com");
        String token = passwordResetService.requestReset(user.getEmail());
        passwordResetService.resetPassword(token, "brand-new-password");

        assertThatThrownBy(() -> passwordResetService.resetPassword(token, "another-password"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void resetPasswordWithExpiredTokenThrows() {
        User user = persistActiveUser("expired-reset-token@example.com");
        String token = "expired-raw-reset-token";

        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(SecureTokens.hash(token));
        resetToken.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        resetToken.setCreatedAt(Instant.now().minus(2, ChronoUnit.HOURS));
        passwordResetTokenRepository.save(resetToken);

        assertThatThrownBy(() -> passwordResetService.resetPassword(token, "brand-new-password"))
                .isInstanceOf(InvalidRequestException.class);
    }
}
