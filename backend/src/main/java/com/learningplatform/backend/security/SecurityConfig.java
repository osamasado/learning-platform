package com.learningplatform.backend.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.CorsUtils;

import lombok.RequiredArgsConstructor;

/**
 * Deny-by-default replacement for the permissive Phase 7 demo config: only
 * the public catalog/trial/contact routes and the auth endpoints stay open.
 * {@code /admin/**}, {@code /teacher/**}, and {@code /student/**} additionally
 * require the matching role; everything else just requires an authenticated
 * session. Per-resource ownership checks (teacher-course assignment, student
 * enrollment) belong on the Phase 3+ endpoints themselves via
 * {@code @PreAuthorize}, once those domain tables exist.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final ProblemDetailAuthenticationEntryPoint authenticationEntryPoint;
    private final ProblemDetailAccessDeniedHandler accessDeniedHandler;

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, SecurityContextRepository securityContextRepository,
            CorsConfigurationSource corsConfigurationSource) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .authorizeHttpRequests(auth -> auth
                        // CORS preflight requests carry no auth/CSRF, and the browser discards the
                        // actual request if this isn't let through unauthenticated.
                        .requestMatchers(CorsUtils::isPreFlightRequest).permitAll()
                        .requestMatchers("/api/v1/public/**", "/api/v1/auth/**", "/actuator/health")
                        .permitAll()
                        // API docs (#13): read-only GETs. The prod profile disables springdoc, so
                        // these routes do not exist there (404) rather than being open.
                        .requestMatchers(HttpMethod.GET, "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html",
                                "/swagger-ui/**")
                        .permitAll()
                        // Signed media download: the URL signature and expiry are the credential
                        // (see MediaController). Only GET, and only this exact shape; issuing a
                        // signed URL (POST /media/{id}/signed-url) stays authenticated.
                        .requestMatchers(HttpMethod.GET, "/api/v1/media/*/content").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole(Role.ADMIN.toUpperCase())
                        .requestMatchers("/api/v1/teacher/**").hasRole(Role.TEACHER.toUpperCase())
                        .requestMatchers("/api/v1/student/**").hasRole(Role.STUDENT.toUpperCase())
                        .anyRequest().authenticated())
                .securityContext(context -> context.securityContextRepository(securityContextRepository))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                // The public catalog/trial/contact forms are anonymous and carry no session
                // cookie, so there's nothing for CSRF to protect there; everything else
                // (auth, /me, admin/teacher/student) does get a session cookie and needs it.
                // The plain (non-XOR) request handler is required here: the default
                // XorCsrfTokenRequestAttributeHandler BREACH-masks the token value it hands out,
                // which is meant for a server-rendered hidden form field, not a JS-read cookie -
                // the SPA frontend echoes the cookie value back verbatim as a header, so the
                // repository's plain cookie value and the expected header value must match exactly.
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .ignoringRequestMatchers("/api/v1/public/**"))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable);

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    /**
     * Exposed as its own bean so {@code AuthController} can save the
     * SecurityContext after a manual (non-formLogin) authentication using the
     * exact same mechanism the filter chain reads it back with.
     */
    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
