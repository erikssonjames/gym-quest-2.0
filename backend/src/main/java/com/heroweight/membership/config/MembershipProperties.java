package com.heroweight.membership.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings under {@code heroweight.membership}.
 *
 * @param enabled whether players are shown that there is such a thing as Plus. Without it only
 *     somebody who has Plus sees it.
 */
@ConfigurationProperties(prefix = "heroweight.membership")
public record MembershipProperties(boolean enabled) {}
