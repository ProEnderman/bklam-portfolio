package com.restaurant.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.env.Profiles;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.mock.env.MockEnvironment;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DevOnlyFeaturesTest {

    private static MockEnvironment env(String profiles) {
        MockEnvironment env = new MockEnvironment();
        if (profiles != null && !profiles.isBlank()) {
            env.setActiveProfiles(profiles.split("\\+"));
        }
        return env;
    }

    @ParameterizedTest
    @CsvSource(nullValues = "none", value = {
            "none, false", "prod, false", "production, false", "staging, false", "eu-west, false",
            "dev+prod, false", "demo+PROD, false",
            "dev, true", "test, true", "local, true", "local-docker, true", "demo, true"})
    void needsAnExplicitDevelopmentProfile(String profiles, boolean allowed) {
        assertThat(DevOnlyFeatures.isAllowed(env(profiles))).isEqualTo(allowed);
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "test", "local", "local-docker", "demo", "prod", "production", "stage", "staging", "other"})
    void profileExpressionMatchesTheRule(String profile) {
        assertThat(Profiles.of(DevOnlyFeatures.PROFILE_EXPRESSION).matches(Set.of(profile)::contains))
                .isEqualTo(DevOnlyFeatures.isAllowed(env(profile)));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "app.email.dev-log-codes", "EMAIL_DEV_LOG_CODES", "SEED_DEMO_USERS_ENABLED", "SEED_PERSONAL_HEAD_ADMIN_ENABLED",
            "demo.order-seed.enabled", "demo.booking-seed.enabled", "app.time-override.enabled"})
    void everySwitchStopsStartupOutsideDevelopment(String key) {
        for (String profiles : new String[]{null, "prod", "dev+prod"}) {
            for (String on : new String[]{"true", "1", "yes", "on"}) {
                assertThatThrownBy(() -> DevOnlyFeatures.rejectOutsideDevelopment(env(profiles).withProperty(key, on)))
                        .as("%s=%s with profiles %s", key, on, profiles)
                        .isInstanceOf(IllegalStateException.class).hasMessageContaining(key);
            }
            assertThatCode(() -> DevOnlyFeatures.rejectOutsideDevelopment(env(profiles).withProperty(key, "false")))
                    .doesNotThrowAnyException();
        }
        assertThatCode(() -> DevOnlyFeatures.rejectOutsideDevelopment(env("demo").withProperty(key, "true")))
                .doesNotThrowAnyException();
    }

    @Test
    void blankAndMissingSwitchesAreOff() {
        assertThatCode(() -> DevOnlyFeatures.rejectOutsideDevelopment(env("prod").withProperty("EMAIL_DEV_LOG_CODES", "")))
                .doesNotThrowAnyException();
        assertThatCode(() -> DevOnlyFeatures.rejectOutsideDevelopment(new StandardEnvironment())).doesNotThrowAnyException();
    }

    @Test
    void virtualTimeFollowsTheSameRule() {
        assertThat(TimeOverrideSupport.isAllowed(env(null))).isFalse();
        assertThat(TimeOverrideSupport.isAllowed(env("prod"))).isFalse();
        assertThat(TimeOverrideSupport.isAllowed(env("dev"))).isTrue();
        assertThat(TimeOverrideSupport.isAllowed(env("dev").withProperty("app.time-override.enabled", "false"))).isFalse();
    }
}
