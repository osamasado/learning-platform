package com.learningplatform.backend.dev;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/** Seeds local sample data at startup; exists only when {@code app.dev-seed.enabled=true} (the dev profile). */
@Component
@ConditionalOnProperty(name = "app.dev-seed.enabled", havingValue = "true")
@RequiredArgsConstructor
public class DevDataSeedRunner implements ApplicationRunner {

    private final DevDataSeeder seeder;

    @Override
    public void run(ApplicationArguments args) {
        seeder.seed();
    }
}
