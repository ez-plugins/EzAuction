package com.skyblockexp.ezauction.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MarketConfigurationTest {

    @Test
    void defaultsEnableEveryFeature() {
        MarketConfiguration config = MarketConfiguration.defaults();
        assertTrue(config.priceHistory().enabled());
        assertTrue(config.categories().enabled());
        assertTrue(config.watchlist().enabled());
        assertTrue(config.offlineEarnings().enabled());
        assertTrue(config.partialBuying().enabled());
        assertTrue(config.timedAuctions().enabled());
        assertEquals(7, config.priceHistory().windowDays());
        assertEquals(1440L, config.timedAuctions().defaultDurationMinutes());
    }

    @Test
    void readsOverridesAndSanitisesValues() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("categories.enabled", false);
        yaml.set("price-history.window-days", -4);
        yaml.set("timed-auctions.min-duration-minutes", 30);
        yaml.set("timed-auctions.max-duration-minutes", 5);
        yaml.set("timed-auctions.default-duration-minutes", 9999);
        MarketConfiguration config = MarketConfiguration.from(yaml);
        assertFalse(config.categories().enabled());
        assertEquals(1, config.priceHistory().windowDays(), "window is clamped to at least a day");
        assertEquals(30L, config.timedAuctions().minDurationMinutes());
        assertEquals(30L, config.timedAuctions().maxDurationMinutes(), "max never drops below min");
        assertEquals(30L, config.timedAuctions().defaultDurationMinutes());
    }
}
