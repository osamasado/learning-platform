package com.learningplatform.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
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
class ActivationServiceTest {

    @Autowired
    private ActivationService activationService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ActivationTokenRepository activationTokenRepository;

    private User persistPendingUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash("hashed-password");
        user.setFullName("Test User");
        user.setRole(Role.STUDENT);
        user.setStatus(UserStatus.PENDING);
        user.setLocale("en");
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return userRepository.save(user);
    }

    @Test
    void activateWithValidTokenMovesUserFromPendingToActive() {
        User user = persistPendingUser("activate-me@example.com");
        String token = activationService.issueToken(user);

        activationService.activate(token);

        User reloaded = userRepository.findById(user.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    void activateWithUnknownTokenThrows() {
        assertThatThrownBy(() -> activationService.activate("not-a-real-token"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void activateWithExpiredTokenThrows() throws Exception {
        User user = persistPendingUser("expired-token@example.com");
        String token = "expired-raw-token";

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        String tokenHash = HexFormat.of().formatHex(digest.digest(token.getBytes()));

        ActivationToken activationToken = new ActivationToken();
        activationToken.setUser(user);
        activationToken.setTokenHash(tokenHash);
        activationToken.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
        activationToken.setCreatedAt(Instant.now().minus(25, ChronoUnit.HOURS));
        activationTokenRepository.save(activationToken);

        assertThatThrownBy(() -> activationService.activate(token))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void activateWithAlreadyUsedTokenThrows() {
        User user = persistPendingUser("reuse-token@example.com");
        String token = activationService.issueToken(user);
        activationService.activate(token);

        assertThatThrownBy(() -> activationService.activate(token))
                .isInstanceOf(InvalidRequestException.class);
    }
}
