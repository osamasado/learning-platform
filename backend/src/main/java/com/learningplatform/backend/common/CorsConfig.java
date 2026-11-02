package com.learningplatform.backend.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Narrow CORS: only the configured frontend origin(s) may call the API from
 * a browser. TODO: move the allowed origin(s) to environment-based config
 * per deployment (dev/staging/prod) once those profiles exist.
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Value("${app.cors.allowed-origins}")
    private String[] allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // Credentials must be allowed for the whole API, not just /public: authenticated
        // routes (/auth, /me, /admin, /teacher, /student) need the session cookie carried
        // cross-origin too.
        registry.addMapping("/api/v1/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PATCH", "PUT", "DELETE")
                .allowedHeaders("*")
                .allowCredentials(true);
    }
}
