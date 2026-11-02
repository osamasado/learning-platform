package com.learningplatform.backend.auth;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "activation_tokens")
@NoArgsConstructor
public class ActivationToken extends SingleUseToken {
}
