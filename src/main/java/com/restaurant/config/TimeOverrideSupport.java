package com.restaurant.config;

import org.springframework.core.env.Environment;

/**
 * Whether virtual time override (request-scoped header / dev API) is allowed in this process.
 * Only with a development profile, see {@link DevOnlyFeatures}.
 */
public final class TimeOverrideSupport {

    private TimeOverrideSupport() {}

    public static boolean isAllowed(Environment env) {
        if (Boolean.parseBoolean(env.getProperty("app.time-override.force-disable", "false"))) {
            return false;
        }
        return DevOnlyFeatures.isAllowed(env)
                && env.getProperty("app.time-override.enabled", Boolean.class, true);
    }
}
