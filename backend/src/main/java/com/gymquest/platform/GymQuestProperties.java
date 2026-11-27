package com.gymquest.platform;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gymquest")
public record GymQuestProperties(Build build, Client client, Web web) {

    /** The build this process was made from. */
    public record Build(String version, String commit) {}

    public record Client(String minAppVersion) {}

    public record Web(List<String> corsAllowedOriginPatterns) {
        public Web {
            corsAllowedOriginPatterns = corsAllowedOriginPatterns == null ? List.of() : List.copyOf(corsAllowedOriginPatterns);
        }
    }
}
