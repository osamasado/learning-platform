package com.learningplatform.backend.common;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Narrow CORS: only the configured frontend origin(s) may call the API from a browser. Exposed
 * as a {@link CorsConfigurationSource} bean (rather than the {@code WebMvcConfigurer}
 * registry-mapping approach) so {@code SecurityConfig} can wire it into the Spring Security
 * filter chain via {@code .cors(...)} - that's what makes CORS headers show up on responses
 * Security itself rejects (401/403) before the request ever reaches the DispatcherServlet's
 * handler mapping, and what lets preflight OPTIONS requests through unauthenticated. TODO: move
 * the allowed origin(s) to environment-based config per deployment (dev/staging/prod) once those
 * profiles exist.
 */
@Configuration
public class CorsConfig {

    @Value("${app.cors.allowed-origins}")
    private String[] allowedOrigins;

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        // Credentials must be allowed for the whole API, not just /public: authenticated
        // routes (/auth, /me, /admin, /teacher, /student) need the session cookie carried
        // cross-origin too.
        configuration.setAllowedOrigins(List.of(allowedOrigins));
        configuration.setAllowedMethods(List.of("GET", "POST", "PATCH", "PUT", "DELETE"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/v1/**", configuration);
        return source;
    }
}
