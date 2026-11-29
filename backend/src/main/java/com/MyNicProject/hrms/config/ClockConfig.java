package com.MyNicProject.hrms.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ClockConfig {

    /** Injected wherever "today" matters, so tests can reason about dates. */
    @Bean
    Clock clock(AppProperties properties) {
        return Clock.system(properties.timeZone());
    }
}
