package com.gymquest.platform;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gymquest")
public record GymQuestProperties(Build build, Client client, Web web, Mail mail) {

    /** The build this process was made from. */
    public record Build(String version, String commit) {}

    public record Client(String minAppVersion) {}

    /** {@code from} is the sender shown on emails; its domain must be verified with the mail provider. */
    public record Mail(String from) {}

    public record Web(List<String> corsAllowedOriginPatterns) {
        public Web {
            corsAllowedOriginPatterns = corsAllowedOriginPatterns == null ? List.of() : List.copyOf(corsAllowedOriginPatterns);
        }
    }
}
