package com.learningplatform.backend.me;

import java.time.Instant;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.learningplatform.backend.security.User;
import com.learningplatform.backend.security.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class MeController {

    private final UserRepository userRepository;
    private final SecurityContextRepository securityContextRepository;

    @GetMapping
    public MeDto getCurrentUser(@AuthenticationPrincipal User principal) {
        return toDto(principal);
    }

    /**
     * Re-fetches a managed entity rather than saving the session's (detached,
     * possibly stale-versioned) principal directly, then pushes the freshly
     * persisted entity back into the session as the new principal - otherwise
     * a second PATCH in the same session would fail with
     * ObjectOptimisticLockingFailureException: the detached principal's
     * @Version never advances past the first update, while the DB row's does.
     */
    @PatchMapping("/preferences")
    public MeDto updatePreferences(@AuthenticationPrincipal User principal, @Valid @RequestBody PreferencesRequest request,
            HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        User managed = userRepository.findById(principal.getId()).orElseThrow();
        managed.setLocale(request.locale());
        managed.setUpdatedAt(Instant.now());
        User saved = userRepository.save(managed);

        Authentication refreshedAuth = UsernamePasswordAuthenticationToken.authenticated(saved, null,
                saved.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(refreshedAuth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        return toDto(saved);
    }

    private MeDto toDto(User user) {
        return new MeDto(user.getId(), user.getEmail(), user.getFullName(), user.getRole(), user.getLocale());
    }
}
