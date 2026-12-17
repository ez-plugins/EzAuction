package com.skyblockexp.ezauction.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class SalesTaxConfigurationTest {

    @Test
    void disabledByDefault() {
        SalesTaxConfiguration config = SalesTaxConfiguration.from(null);
        assertFalse(config.enabled());
        assertEquals(0.0, config.rateFor(SalesTaxConfiguration.Channel.LISTING, p -> false));
    }

    @Test
    void appliesBaseRateTiersAndExemption() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("enabled", true);
        yaml.set("percent", 10.0);
        yaml.set("apply-to.orders", false);
        yaml.set("tiers", List.of("ezauction.tax.vip: 2.5", "ezauction.tax.mvp: 5", "broken"));
        SalesTaxConfiguration config = SalesTaxConfiguration.from(yaml);

        SalesTaxConfiguration.Channel listing = SalesTaxConfiguration.Channel.LISTING;
        assertEquals(10.0, config.rateFor(listing, null), "offline sellers pay the base rate");
        assertEquals(10.0, config.rateFor(listing, p -> false));
        assertEquals(5.0, config.rateFor(listing, Set.of("ezauction.tax.mvp")::contains));
        assertEquals(2.5, config.rateFor(listing, Set.of("ezauction.tax.mvp", "ezauction.tax.vip")::contains));
        assertEquals(0.0, config.rateFor(listing, Set.of(SalesTaxConfiguration.EXEMPT_PERMISSION)::contains));
        assertEquals(0.0, config.rateFor(SalesTaxConfiguration.Channel.ORDER, p -> false));
        assertEquals(10.0, config.rateFor(SalesTaxConfiguration.Channel.LIVE, p -> false));
    }

    @Test
    void clampsPercent() {
        assertEquals(100.0, new SalesTaxConfiguration(true, 250, true, true, true, null).percent());
        assertEquals(0.0, new SalesTaxConfiguration(true, -5, true, true, true, null).percent());
    }
}
