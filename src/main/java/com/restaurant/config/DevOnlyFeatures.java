package com.restaurant.config;

import org.springframework.core.env.Environment;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Single rule for features that must never run in production: login codes in the log, seeded accounts,
 * demo data generators and virtual time.
 * <p>They need an explicitly active development profile. Running without any profile counts as production,
 * and a production-like profile always wins over a development one.
 */
public final class DevOnlyFeatures {

    /** For {@code @Profile}; keep in sync with the sets below. */
    public static final String PROFILE_EXPRESSION =
            "(dev | test | local | local-docker | demo) & !(prod | production | stage | staging)";

    private static final Set<String> DEV_PROFILES = Set.of("dev", "test", "local", "local-docker", "demo");
    private static final Set<String> PRODUCTION_LIKE = Set.of("prod", "production", "stage", "staging");

    private static final List<String> SWITCHES = List.of(
            "app.email.dev-log-codes",
            "EMAIL_DEV_LOG_CODES",
            "SEED_DEMO_USERS_ENABLED",
            "SEED_PERSONAL_HEAD_ADMIN_ENABLED",
            "demo.order-seed.enabled",
            "demo.booking-seed.enabled",
            "app.time-override.enabled");

    private DevOnlyFeatures() {}

    public static boolean isAllowed(Environment env) {
        List<String> active = Arrays.stream(env.getActiveProfiles()).map(p -> p.toLowerCase(Locale.ROOT)).toList();
        return active.stream().anyMatch(DEV_PROFILES::contains) && active.stream().noneMatch(PRODUCTION_LIKE::contains);
    }

    /** Fails startup when a development-only switch is on outside a development profile. */
    public static void rejectOutsideDevelopment(Environment env) {
        if (isAllowed(env)) {
            return;
        }
        for (String key : SWITCHES) {
            // Boolean conversion, not parseBoolean: Spring also accepts "1", "yes" and "on".
            if (Boolean.TRUE.equals(env.getProperty(key, Boolean.class))) {
                throw new IllegalStateException("'" + key + "' is a development-only switch. Turn it off, or activate "
                        + "one of the profiles dev, test, local, local-docker, demo on a local machine.");
            }
        }
    }
}
