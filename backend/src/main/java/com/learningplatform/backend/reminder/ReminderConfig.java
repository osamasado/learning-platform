package com.learningplatform.backend.reminder;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
class ReminderConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
