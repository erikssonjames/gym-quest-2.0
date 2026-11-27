package com.gymquest.platform;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "gymquest")
public record GymQuestProperties(Build build, Client client, Web web, Mail mail) {

    /** The build this process was made from. */
    public record Build(String version, String commit) {}

    public record Client(String minAppVersion) {}

    /**
     * @param from the sender shown on emails, as {@code Name <address>}. Its domain must be verified
     *     with the mail provider.
     * @param replyTo where an answer to an email goes, or blank to leave that to the sender address
     */
    public record Mail(String from, String replyTo) {}

    public record Web(List<String> corsAllowedOriginPatterns) {
        public Web {
            corsAllowedOriginPatterns = corsAllowedOriginPatterns == null ? List.of() : List.copyOf(corsAllowedOriginPatterns);
        }
    }
}
