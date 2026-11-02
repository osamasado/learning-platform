package com.learningplatform.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;
import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.security.Role;
import com.learningplatform.backend.security.TestUsers;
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
        return userRepository.save(TestUsers.build(email, "hashed-password", Role.STUDENT, UserStatus.PENDING));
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
    void activateWithExpiredTokenThrows() {
        User user = persistPendingUser("expired-token@example.com");
        String token = "expired-raw-token";

        ActivationToken activationToken = new ActivationToken();
        activationToken.setUser(user);
        activationToken.setTokenHash(SingleUseTokens.hash(token));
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
