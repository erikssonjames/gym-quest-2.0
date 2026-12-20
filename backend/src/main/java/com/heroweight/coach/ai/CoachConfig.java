package com.heroweight.coach.ai;

import com.heroweight.coach.config.CoachProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class CoachConfig {

    private static final Logger log = LoggerFactory.getLogger(CoachConfig.class);

    /**
     * Claude, once there is a key for it (heroweight.coach.claude.api-key). Without one the app does
     * not offer to build workouts, or a stand-in builds them on a developer's machine.
     */
    @Bean
    Coach coach(CoachProperties properties) {
        if (!properties.claude().apiKey().isBlank()) {
            return new ClaudeCoach(properties.claude());
        }
        if (properties.standIn()) {
            log.warn("workouts are built by a stand-in, not by AI (heroweight.coach.stand-in)");
            return new StandInCoach();
        }
        log.warn("there is no key for Claude (heroweight.coach.claude.api-key); no workouts are built with AI");
        return new Coach() {
            @Override
            public boolean enabled() {
                return false;
            }

            @Override
            public Answer suggest(Brief brief) {
                throw new CoachFailure(CoachFailure.Reason.NO_ANSWER, true, "there is no key for Claude", null);
            }
        };
    }
}
