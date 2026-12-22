package com.sreeyasewu.assetlending.common;

import org.springframework.stereotype.Component;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import java.time.*;
@Component
public class BusinessTime {
    private final Clock clock;
    public BusinessTime(Clock clock) { this.clock = clock; }
    public Instant now() { return clock.instant(); }
    public LocalDate today() { return LocalDate.now(clock); }
    public LocalDate dateOf(Instant instant) { return instant.atZone(clock.getZone()).toLocalDate(); }
    public OffsetDateTime timestamp(Instant instant) { return instant == null ? null : instant.atZone(clock.getZone()).toOffsetDateTime(); }
    @Configuration
    static class ClockConfiguration {
        @Bean Clock businessClock(@Value("${app.business-zone:Asia/Jakarta}") String zone) { return Clock.system(ZoneId.of(zone)); }
    }
}

