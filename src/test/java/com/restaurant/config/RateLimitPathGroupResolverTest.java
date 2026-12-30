package com.restaurant.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitPathGroupResolverTest {

    private final RateLimitPathGroupResolver resolver = new RateLimitPathGroupResolver();

    @Test
    void authPrefixWins() {
        assertThat(resolver.resolve("/api/auth/login", "POST")).isEqualTo("auth");
    }

    @Test
    void publicPrefixWinsOverWriteForOrders() {
        assertThat(resolver.resolve("/api/public/orders", "POST")).isEqualTo("public");
    }

    @Test
    void postOrdersIsWrite() {
        assertThat(resolver.resolve("/api/orders", "POST")).isEqualTo("write");
    }

    @Test
    void getOrdersIsStandard() {
        assertThat(resolver.resolve("/api/orders", "GET")).isEqualTo("standard");
    }

    @Test
    void loyaltyPostUsesLoyaltyBucket() {
        assertThat(resolver.resolve("/api/loyalty/bonus/earn", "POST")).isEqualTo("loyalty");
    }

    @Test
    void telegramPaymentUsesTelegramBucket() {
        assertThat(resolver.resolve("/api/telegram-payment/callback", "POST")).isEqualTo("telegram");
    }

    /** Reading the session on page load must not use up the login limit; credential endpoints stay strict. */
    @ParameterizedTest
    @CsvSource({
            "GET, /api/auth/me, standard",
            "GET, /api/auth/csrf, standard",
            "POST, /api/auth/login/request-code, auth",
            "POST, /api/auth/login/verify, auth",
            "POST, /api/auth/refresh, auth",
            "POST, /api/auth/me, auth",
            "GET, /api/auth/me/other, auth"})
    void onlySessionChecksLeaveTheAuthBucket(String method, String uri, String group) {
        assertThat(resolver.resolve(uri, method)).isEqualTo(group);
    }
}
