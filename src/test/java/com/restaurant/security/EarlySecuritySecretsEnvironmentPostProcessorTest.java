package com.restaurant.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EarlySecuritySecretsEnvironmentPostProcessorTest {

    private static final String LONG_VALUE = "x".repeat(40);

    private final EarlySecuritySecretsEnvironmentPostProcessor validator =
            new EarlySecuritySecretsEnvironmentPostProcessor();

    private static MockEnvironment env(String jwtValue) {
        return new MockEnvironment()
                .withProperty("jwt.secret", jwtValue)
                .withProperty("qr.signing.secret", LONG_VALUE)
                .withProperty("forecast.internal_jwt.secret", Base64.getEncoder().encodeToString(new byte[32]));
    }

    @Test
    void acceptsNonPlaceholderValues() {
        assertThatCode(() -> validator.postProcessEnvironment(env(LONG_VALUE), new SpringApplication()))
                .doesNotThrowAnyException();
    }

    /** The placeholder published in .env.example must never work as a signing key. */
    @Test
    void rejectsPlaceholderFromEnvExample() {
        assertThatThrownBy(() -> validator.postProcessEnvironment(
                env("REPLACE_WITH_RANDOM_SECRET_MIN_32_CHARS"), new SpringApplication()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("placeholder");
    }
}
