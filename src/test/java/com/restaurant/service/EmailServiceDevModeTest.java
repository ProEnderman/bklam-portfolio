package com.restaurant.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class EmailServiceDevModeTest {

    private final RestTemplate http = mock(RestTemplate.class);

    private EmailService service(boolean devLogCodes, String... profiles) {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles(profiles);
        EmailService service = new EmailService(http, env);
        ReflectionTestUtils.setField(service, "devLogCodes", devLogCodes);
        ReflectionTestUtils.setField(service, "apiKey", "");
        return service;
    }

    @Test
    void devFlagSkipsEmailOutsideProd() {
        assertThatCode(() -> service(true, "dev").sendVerificationCode("worker@demo.test", "000000"))
                .doesNotThrowAnyException();
        verifyNoInteractions(http);
    }

    @Test
    void devFlagIsIgnoredInProd() {
        assertThatThrownBy(() -> service(true, "prod").sendVerificationCode("worker@demo.test", "000000"))
                .hasMessageContaining("SMTP2GO API key is not configured");
    }

    /** A deployment that forgets to set a profile must not log login codes. */
    @Test
    void devFlagIsIgnoredWithoutAnyProfile() {
        assertThatThrownBy(() -> service(true).sendVerificationCode("worker@demo.test", "000000"))
                .hasMessageContaining("SMTP2GO API key is not configured");
    }

    @Test
    void missingApiKeyStillFailsByDefault() {
        assertThatThrownBy(() -> service(false, "dev").sendVerificationCode("worker@demo.test", "000000"))
                .hasMessageContaining("SMTP2GO API key is not configured");
    }
}
