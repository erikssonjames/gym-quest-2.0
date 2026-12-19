package com.heroweight.platform;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "heroweight")
public record HeroWeightProperties(Build build, Client client, Web web, Mail mail, Events events, Legal legal) {

    /** The build this process was made from. */
    public record Build(String version, String commit) {}

    public record Client(String minAppVersion) {}

    /**
     * What the privacy policy and the terms rest on that is a setting and not a sentence.
     *
     * @param minimumAge the youngest a person may be to have an account
     * @param contactEmail where a person reaches whoever answers for their data. It is printed in
     *     the policy, the terms and the app.
     */
    public record Legal(int minimumAge, String contactEmail) {}

    /**
     * How long an event between modules whose listener did not finish is left alone, and for how
     * long it is tried again. The values and what they mean are in application.yaml.
     */
    public record Events(Duration retryAfter, Duration giveUpAfter) {}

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
