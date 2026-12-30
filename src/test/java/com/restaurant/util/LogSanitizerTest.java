package com.restaurant.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class LogSanitizerTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Key (username)=(jane.doe+x@mail.example.com) already exists | Key (username)=(j***@mail.example.com) already exists",
            "to: a@b.example, c@d.example | to: a***@b.example, c***@d.example",
            "phone=+70001234567 | phone=***67",
            "Invalid phone number: 8 (000) 123-45-67 | Invalid phone number: ***67",
            "phone +7 000 123 45 67 ok | phone ***67 ok"})
    void masksPersonalDataInsideText(String text, String expected) {
        assertThat(LogSanitizer.maskPersonalData(text)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "2026-01-31 23:59:59 GET /api/orders/12345 -> 200 in 14ms",
            "challengeId: 71234567-8123-4567-8123-456781234567",
            "epoch 1767222000000, amount 81234567.89, version 10.1.63",
            "com.restaurant.Foo$$SpringCGLIB$$0@1b2c3d4e"})
    void leavesTechnicalValuesAlone(String text) {
        assertThat(LogSanitizer.maskPersonalData(text)).isEqualTo(text);
    }

    @Test
    void masksKnownValues() {
        assertThat(LogSanitizer.maskEmail("jane@example.com")).isEqualTo("j***@example.com");
        assertThat(LogSanitizer.maskEmail("jane")).isEqualTo("j***");
        assertThat(LogSanitizer.maskEmail(null)).isEqualTo("(none)");
        assertThat(LogSanitizer.maskPhone("+70001234567")).isEqualTo("***67");
        assertThat(LogSanitizer.maskPhone("123")).isEqualTo("***");
    }
}
