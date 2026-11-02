package com.learningplatform.backend.auth;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface SingleUseTokenRepository<T extends SingleUseToken> extends JpaRepository<T, UUID> {

    Optional<T> findByTokenHash(String tokenHash);
}
