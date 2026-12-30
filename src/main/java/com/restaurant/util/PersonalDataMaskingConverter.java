package com.restaurant.util;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.pattern.CompositeConverter;

/** Logback conversion word {@code %mask(...)}: last line of defence for emails and phone numbers in log output. */
public class PersonalDataMaskingConverter extends CompositeConverter<ILoggingEvent> {

    @Override
    protected String transform(ILoggingEvent event, String formatted) {
        return LogSanitizer.maskPersonalData(formatted);
    }
}
