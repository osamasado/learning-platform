package com.learningplatform.backend.admin;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.learningplatform.backend.auth.ActivationService;
import com.learningplatform.backend.common.InvalidRequestException;
import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;
import com.learningplatform.backend.security.UserStatus;

import lombok.RequiredArgsConstructor;

/**
 * Admin-facing CRUD over the same {@code users} table #21 already built; no
 * separate teacher/student profile table exists in the data model. Accounts
 * created here start {@link UserStatus#PENDING} with an unusable random
 * password; {@link #createUser} also issues an activation token (#38) so the
 * account is actually usable, since no email delivery exists yet to send one
 * automatically (Phase 8).
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ActivationService activationService;

    public List<AdminUserDto> listUsers(String role) {
        List<User> users = role == null ? userRepository.findAll() : userRepository.findByRole(role);
        return users.stream().map(this::toDto).toList();
    }

    public AdminUserDto getUser(UUID id) {
        return toDto(findOrThrow(id));
    }

    @Transactional
    public CreatedUserDto createUser(CreateUserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new InvalidRequestException("An account with this email already exists.");
        }

        User user = new User();
        user.setEmail(request.email());
        user.setFullName(request.fullName());
        user.setRole(request.role());
        user.setLocale(request.locale());
        user.setStatus(UserStatus.PENDING);
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID() + UUID.randomUUID().toString()));
        Instant now = Instant.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        user = userRepository.save(user);

        String activationToken = activationService.issueToken(user);
        return new CreatedUserDto(toDto(user), activationToken);
    }

    @Transactional
    public AdminUserDto updateUser(UUID id, UpdateUserRequest request) {
        User user = findOrThrow(id);
        user.setFullName(request.fullName());
        user.setRole(request.role());
        user.setLocale(request.locale());
        user.setUpdatedAt(Instant.now());

        return toDto(userRepository.save(user));
    }

    @Transactional
    public AdminUserDto suspendUser(UUID id) {
        User user = findOrThrow(id);
        user.setStatus(UserStatus.SUSPENDED);
        user.setUpdatedAt(Instant.now());

        return toDto(userRepository.save(user));
    }

    @Transactional
    public AdminUserDto reactivateUser(UUID id) {
        User user = findOrThrow(id);
        if (UserStatus.PENDING.equals(user.getStatus())) {
            throw new InvalidRequestException("Pending accounts must be activated, not reactivated.");
        }
        user.setStatus(UserStatus.ACTIVE);
        user.setUpdatedAt(Instant.now());

        return toDto(userRepository.save(user));
    }

    private User findOrThrow(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("No user found with id '" + id + "'"));
    }

    private AdminUserDto toDto(User user) {
        return new AdminUserDto(user.getId(), user.getEmail(), user.getFullName(), user.getRole(), user.getStatus(),
                user.getLocale(), user.getCreatedAt(), user.getUpdatedAt());
    }
}
