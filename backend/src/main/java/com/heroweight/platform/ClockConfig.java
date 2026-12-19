package com.heroweight.platform;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ClockConfig {

    /** The one clock the service reads the time from. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
