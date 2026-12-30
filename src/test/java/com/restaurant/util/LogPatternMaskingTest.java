package com.restaurant.util;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.PatternLayout;
import ch.qos.logback.classic.spi.LoggingEvent;
import ch.qos.logback.classic.util.LogbackMDCAdapter;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.logging.logback.WhitespaceThrowableProxyConverter;
import org.springframework.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs the real patterns from application.yml, including the exception part. */
class LogPatternMaskingTest {

    @ParameterizedTest
    @ValueSource(strings = {"logging.pattern.console", "logging.pattern.file"})
    void hidesPersonalDataInMessagesAndExceptions(String property) {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));

        LoggerContext context = new LoggerContext();
        context.setMDCAdapter(new LogbackMDCAdapter());
        PatternLayout layout = new PatternLayout();
        layout.setContext(context);
        layout.getInstanceConverterMap().put("mask", PersonalDataMaskingConverter::new);
        layout.getInstanceConverterMap().put("wEx", WhitespaceThrowableProxyConverter::new);
        layout.setPattern(yaml.getObject().getProperty(property));
        layout.start();

        Exception failure = new IllegalStateException("Key (username)=(jane@example.com) already exists");
        String line = layout.doLayout(new LoggingEvent("test", context.getLogger("test"), Level.ERROR,
                "guest +70001234567, user jane@example.com", failure, null));

        assertThat(line).contains("guest ***67, user j***@example.com").contains("(username)=(j***@example.com)")
                .doesNotContain("jane@").doesNotContain("70001234567").doesNotContain("%").doesNotContain("nopex");
        assertThat(line.split("IllegalStateException", -1)).as("stack trace printed once").hasSize(2);
    }
}
