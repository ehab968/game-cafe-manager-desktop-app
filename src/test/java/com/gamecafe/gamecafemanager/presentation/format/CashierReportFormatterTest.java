package com.gamecafe.gamecafemanager.presentation.format;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class CashierReportFormatterTest {
    private final CashierReportFormatter formatter=new CashierReportFormatter();

    @Test void formatsPersistedInstantInCairoWithoutChangingIt() {
        Instant stored=Instant.parse("2026-12-12T04:13:35.408929Z");
        assertEquals("12/12/2026  06:13:35 AM",formatter.dateTime(stored));
        assertEquals("2026-12-12T04:13:35.408929Z",stored.toString());
    }

    @Test void formatsDurationAndMoneyForDisplay() {
        assertEquals("1h 30m 15s",formatter.duration(Duration.ofSeconds(5415)));
        assertEquals("0h 0m 2s",formatter.duration(Duration.ofMillis(2970)));
        assertEquals("160.00 EGP",formatter.money(new BigDecimal("160")));
        assertEquals("Price 2",formatter.label("PRICE_2"));
        assertEquals("Session Started",formatter.label("SESSION_STARTED"));
        assertFalse(formatter.value(Duration.ofSeconds(90)).contains("PT"));
    }
}
