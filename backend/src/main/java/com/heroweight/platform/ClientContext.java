package com.heroweight.platform;

import org.slf4j.MDC;

/**
 * What the calling app said about itself on the current request. Either value is null when the
 * header was missing or unusable. Read from the logging context, which the HTTP filter fills in.
 */
public record ClientContext(String appVersion, String platform) {

    public static ClientContext current() {
        return new ClientContext(MDC.get(LogKeys.APP_VERSION), MDC.get(LogKeys.PLATFORM));
    }
}
