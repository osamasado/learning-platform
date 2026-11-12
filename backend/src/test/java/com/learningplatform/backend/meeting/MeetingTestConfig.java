package com.learningplatform.backend.meeting;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Replaces the manual provider with a recording fake so tests can assert provider calls. */
@TestConfiguration
public class MeetingTestConfig {

    @Bean
    @Primary
    FakeMeetingProvider fakeMeetingProvider() {
        return new FakeMeetingProvider();
    }
}
