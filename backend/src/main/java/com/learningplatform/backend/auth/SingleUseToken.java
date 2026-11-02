package com.learningplatform.backend.auth;

import java.time.Instant;
import java.util.UUID;

import com.learningplatform.backend.security.User;

import jakarta.persistence.Column;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

/**
 * Common shape for {@code ActivationToken} and {@code PasswordResetToken}:
 * a random value handed to the user, only its hash stored at rest, tied to a
 * user, single-use ({@code usedAt}), time-limited ({@code expiresAt}).
 */
@MappedSuperclass
@Getter
@Setter
public abstract class SingleUseToken {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "token_hash", nullable = false, unique = true)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
