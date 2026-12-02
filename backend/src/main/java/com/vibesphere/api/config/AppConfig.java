package com.vibesphere.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

@Configuration
@EnableScheduling
public class AppConfig {
    /** Injectable clock so time-dependent services can be tested with a fixed clock. */
    @Bean Clock clock() { return Clock.systemUTC(); }
}
