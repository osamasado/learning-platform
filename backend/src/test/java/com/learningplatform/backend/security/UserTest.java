package com.learningplatform.backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UserTest {

    private User userWith(String role, String status) {
        User user = new User();
        user.setEmail("teacher@example.com");
        user.setPasswordHash("hashed-password");
        user.setFullName("Test User");
        user.setRole(role);
        user.setStatus(status);
        user.setLocale("en");
        return user;
    }

    @Test
    void usernameAndPasswordDelegateToEmailAndPasswordHash() {
        User user = userWith(Role.TEACHER, UserStatus.ACTIVE);

        assertThat(user.getUsername()).isEqualTo("teacher@example.com");
        assertThat(user.getPassword()).isEqualTo("hashed-password");
    }

    @Test
    void authoritiesAreRolePrefixedAndUppercased() {
        User user = userWith(Role.TEACHER, UserStatus.ACTIVE);

        assertThat(user.getAuthorities())
                .extracting(Object::toString)
                .containsExactly("ROLE_TEACHER");
    }

    @Test
    void onlyActiveAccountsAreEnabled() {
        assertThat(userWith(Role.STUDENT, UserStatus.ACTIVE).isEnabled()).isTrue();
        assertThat(userWith(Role.STUDENT, UserStatus.PENDING).isEnabled()).isFalse();
        assertThat(userWith(Role.STUDENT, UserStatus.SUSPENDED).isEnabled()).isFalse();
    }

    @Test
    void onlySuspendedAccountsAreLocked() {
        assertThat(userWith(Role.STUDENT, UserStatus.SUSPENDED).isAccountNonLocked()).isFalse();
        assertThat(userWith(Role.STUDENT, UserStatus.ACTIVE).isAccountNonLocked()).isTrue();
        assertThat(userWith(Role.STUDENT, UserStatus.PENDING).isAccountNonLocked()).isTrue();
    }

    @Test
    void accountAndCredentialsAreNeverExpired() {
        User user = userWith(Role.ADMIN, UserStatus.ACTIVE);

        assertThat(user.isAccountNonExpired()).isTrue();
        assertThat(user.isCredentialsNonExpired()).isTrue();
    }
}
