package com.learningplatform.backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.TestcontainersConfiguration;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@Transactional
class DatabaseUserDetailsServiceTest {

    @Autowired
    private DatabaseUserDetailsService userDetailsService;

    @Autowired
    private UserRepository userRepository;

    @Test
    void loadUserByUsernameReturnsPersistedUserByEmail() {
        User user = new User();
        user.setEmail("student@example.com");
        user.setPasswordHash("hashed-password");
        user.setFullName("Test Student");
        user.setRole(Role.STUDENT);
        user.setStatus(UserStatus.ACTIVE);
        user.setLocale("en");
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        UserDetails loaded = userDetailsService.loadUserByUsername("student@example.com");

        assertThat(loaded.getUsername()).isEqualTo("student@example.com");
        assertThat(loaded.getPassword()).isEqualTo("hashed-password");
    }

    @Test
    void loadUserByUsernameWithUnknownEmailThrows() {
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("does-not-exist@example.com"))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessageContaining("does-not-exist@example.com");
    }
}
