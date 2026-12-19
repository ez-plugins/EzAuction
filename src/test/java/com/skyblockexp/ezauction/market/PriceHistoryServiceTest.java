package com.skyblockexp.ezauction.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class PriceHistoryServiceTest {

    private static final long DAY = 86_400_000L;

    private PriceHistoryService service(int maxSamples, int windowDays) {
        return new PriceHistoryService(
                new MarketConfiguration.PriceHistory(true, maxSamples, windowDays, true, true), null);
    }

    @Test
    void averageIsWeightedByQuantity() {
        PriceHistoryService history = service(100, 7);
        long now = System.currentTimeMillis();
        history.recordSale("DIAMOND", 10.0, 1, now);
        history.recordSale("DIAMOND", 20.0, 3, now);
        PriceHistoryService.Stats stats = history.statsFor("DIAMOND", now);
        assertNotNull(stats);
        assertEquals(17.5, stats.average(), 1e-9);
        assertEquals(10.0, stats.min());
        assertEquals(20.0, stats.max());
        assertEquals(2, stats.sales());
    }

    @Test
    void ignoresSalesOutsideWindowAndUnknownItems() {
        PriceHistoryService history = service(100, 2);
        long now = System.currentTimeMillis();
        history.recordSale("IRON_INGOT", 99.0, 1, now - 5 * DAY);
        assertNull(history.statsFor("IRON_INGOT", now), "only an old sale exists");
        history.recordSale("IRON_INGOT", 4.0, 1, now - DAY);
        assertEquals(4.0, history.statsFor("IRON_INGOT", now).average());
        assertNull(history.statsFor("GOLD_INGOT", now));
    }

    @Test
    void keepsOnlyTheMostRecentSamples() {
        PriceHistoryService history = service(5, 7);
        long now = System.currentTimeMillis();
        for (int i = 1; i <= 8; i++) {
            history.recordSale("COAL", i, 1, now + i);
        }
        PriceHistoryService.Stats stats = history.statsFor("COAL", now + 100);
        assertEquals(5, stats.sales());
        assertEquals(4.0, stats.min(), "oldest three samples were dropped");
        assertEquals(8.0, stats.last());
    }
}
