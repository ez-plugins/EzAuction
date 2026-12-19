package com.skyblockexp.ezauction.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class MarketSubcommandsTest {

    @Test
    void parsesDurations() {
        assertEquals(Duration.ofMinutes(30), MarketSubcommands.parseDuration("30m"));
        assertEquals(Duration.ofHours(6), MarketSubcommands.parseDuration("6h"));
        assertEquals(Duration.ofDays(2), MarketSubcommands.parseDuration("2D"));
        assertEquals(Duration.ofMinutes(90), MarketSubcommands.parseDuration("90"));
        assertNull(MarketSubcommands.parseDuration("soon"));
        assertNull(MarketSubcommands.parseDuration("-5m"));
        assertNull(MarketSubcommands.parseDuration(""));
    }

    @Test
    void parsesAmounts() {
        assertEquals(12.5, MarketSubcommands.parseAmount("12.5"));
        assertEquals(12.5, MarketSubcommands.parseAmount("12,5"));
        assertNull(MarketSubcommands.parseAmount("0"));
        assertNull(MarketSubcommands.parseAmount("-3"));
        assertNull(MarketSubcommands.parseAmount("NaN"));
        assertNull(MarketSubcommands.parseAmount("abc"));
    }
}
