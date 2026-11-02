package com.learningplatform.backend.auth;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "password_reset_tokens")
@NoArgsConstructor
public class PasswordResetToken extends SingleUseToken {
}
