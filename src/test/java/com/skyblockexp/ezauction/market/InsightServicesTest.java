package com.skyblockexp.ezauction.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.skyblockexp.ezauction.model.AuctionListing;
import java.io.File;
import java.nio.file.Files;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;

class InsightServicesTest {

    @TempDir
    File dir;

    @BeforeEach
    void setUp() {
        if (MockBukkit.isMocked()) {
            MockBukkit.unmock();
        }
        MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        if (MockBukkit.isMocked()) {
            MockBukkit.unmock();
        }
    }

    @Test
    void leaderboardOrdersByRevenueOrSalesAndIgnoresBadValues() {
        SellerStatsService stats = new SellerStatsService(new MarketConfiguration.Leaderboard(true, 10), null);
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        stats.recordSale(a, "Alice", 100.0);
        stats.recordSale(b, "Bob", 30.0);
        stats.recordSale(b, "Bob", 30.0);
        stats.recordSale(b, "Bob", Double.NaN);
        stats.recordSale(b, "Bob", -5.0);
        stats.recordSale(null, "Nobody", 10.0);
        assertEquals("Alice", stats.top(SellerStatsService.Order.REVENUE, 10).get(0).name());
        assertEquals("Bob", stats.top(SellerStatsService.Order.SALES, 10).get(0).name());
        assertEquals(2, stats.get(b).sales());
        assertEquals(1, stats.top(SellerStatsService.Order.REVENUE, 1).size(), "limit is honoured");
        assertNull(stats.get(UUID.randomUUID()));
    }

    @Test
    void leaderboardDisabledRecordsNothing() {
        SellerStatsService stats = new SellerStatsService(new MarketConfiguration.Leaderboard(false, 10), null);
        stats.recordSale(UUID.randomUUID(), "Alice", 10.0);
        assertTrue(stats.top(SellerStatsService.Order.REVENUE, 10).isEmpty());
    }

    @Test
    void leaderboardSurvivesSaveAndLoad() {
        YamlDataFile file = new YamlDataFile(dir, "seller-stats.yml", Logger.getAnonymousLogger());
        MarketConfiguration.Leaderboard settings = new MarketConfiguration.Leaderboard(true, 10);
        SellerStatsService first = new SellerStatsService(settings, file);
        UUID id = UUID.randomUUID();
        first.recordSale(id, "Alice", 42.5);
        first.save();
        SellerStatsService second = new SellerStatsService(settings, file);
        second.load();
        assertEquals(42.5, second.get(id).revenue(), 1e-9);
        assertEquals("Alice", second.get(id).name());
    }

    private AuctionListing listing(UUID seller, double price) {
        return AuctionListing.global("id", seller, price, System.currentTimeMillis() - 1,
                new ItemStack(Material.DIAMOND, 3), 0.0);
    }

    @Test
    void expiredListingsAreCappedRemovedAndPersisted() {
        YamlDataFile file = new YamlDataFile(dir, "expired.yml", Logger.getAnonymousLogger());
        MarketConfiguration.Relist settings = new MarketConfiguration.Relist(true, 14, 2, 24);
        ExpiredListingStore store = new ExpiredListingStore(settings, file);
        UUID seller = UUID.randomUUID();
        store.onExpired(listing(seller, 10));
        store.onExpired(listing(seller, 20));
        store.onExpired(listing(seller, 30));
        List<ExpiredListingStore.Entry> entries = store.list(seller);
        assertEquals(2, entries.size(), "oldest entry dropped beyond the cap");
        assertEquals(30.0, entries.get(0).price(), "newest first");

        store.save();
        ExpiredListingStore reloaded = new ExpiredListingStore(settings, file);
        reloaded.load();
        assertEquals(2, reloaded.list(seller).size());
        assertEquals(Material.DIAMOND, reloaded.list(seller).get(0).item().getType());

        ExpiredListingStore.Entry first = reloaded.list(seller).get(0);
        assertTrue(reloaded.remove(seller, first));
        assertFalse(reloaded.remove(seller, first), "a relist can only consume an entry once");
        assertEquals(1, reloaded.list(seller).size());
    }

    @Test
    void expiredListingsDisabledOrInvalidAreIgnored() {
        ExpiredListingStore off = new ExpiredListingStore(new MarketConfiguration.Relist(false, 14, 10, 24), null);
        UUID seller = UUID.randomUUID();
        off.onExpired(listing(seller, 10));
        assertTrue(off.list(seller).isEmpty());
        ExpiredListingStore on = new ExpiredListingStore(new MarketConfiguration.Relist(true, 14, 10, 24), null);
        on.onExpired(listing(seller, 0));
        assertTrue(on.list(seller).isEmpty(), "zero price is not relistable");
    }

    @Test
    void auditLinesCannotBeForged() {
        String line = AuditLog.format(Instant.EPOCH, "SOLD", "item", "Stone\nFAKE | seller=admin", "x", null);
        assertFalse(line.contains("\n"));
        assertEquals(4, line.split("\\|").length, "player text must not add field separators");
        assertTrue(AuditLog.clean("a".repeat(500)).length() <= 120);
    }

    @Test
    void auditLogWritesAndRotates() throws Exception {
        AuditLog log = new AuditLog(new MarketConfiguration.AuditLogSettings(true, 64), dir, Logger.getAnonymousLogger());
        for (int i = 0; i < 1200; i++) {
            log.log("LISTED", "id", "listing-" + i, "item", "x".repeat(60));
        }
        log.close();
        File current = new File(dir, "audit.log");
        assertTrue(current.isFile());
        assertTrue(new File(dir, "audit.log.1").isFile(), "rotated once the size limit was passed");
        assertTrue(Files.readAllLines(current.toPath()).get(0).contains("LISTED"));
    }

    @Test
    void auditLogDisabledWritesNothing() {
        AuditLog log = new AuditLog(new MarketConfiguration.AuditLogSettings(false, 64), dir, Logger.getAnonymousLogger());
        log.log("LISTED", "id", "1");
        log.close();
        assertFalse(new File(dir, "audit.log").exists());
    }

    @Test
    void newConfigDefaultsAndClamping() {
        MarketConfiguration defaults = MarketConfiguration.defaults();
        assertTrue(defaults.expiryReminders().enabled());
        assertEquals(60, defaults.expiryReminders().warnMinutes());
        assertEquals(24, defaults.relist().durationHours());
        org.bukkit.configuration.file.YamlConfiguration yaml = new org.bukkit.configuration.file.YamlConfiguration();
        yaml.set("relist.max-per-player", 100000);
        yaml.set("leaderboard.size", -3);
        yaml.set("audit-log.enabled", false);
        MarketConfiguration config = MarketConfiguration.from(yaml);
        assertEquals(100, config.relist().maxPerPlayer());
        assertEquals(1, config.leaderboard().size());
        assertFalse(config.auditLog().enabled());
    }

    @Test
    void messageFilesHaveTheSameMarketKeysInEveryLanguage() throws Exception {
        java.util.Set<String> reference = null;
        for (String lang : List.of("en", "es", "nl", "zh")) {
            try (var in = getClass().getResourceAsStream("/messages/messages_" + lang + ".yml")) {
                org.bukkit.configuration.file.YamlConfiguration yaml = org.bukkit.configuration.file.YamlConfiguration
                        .loadConfiguration(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                var section = yaml.getConfigurationSection("market");
                assertTrue(section != null, lang + " has a market block");
                java.util.Set<String> keys = section.getKeys(true);
                assertTrue(keys.contains("relist.done") && keys.contains("inspect.line"), lang);
                if (reference == null) {
                    reference = keys;
                } else {
                    assertEquals(reference, keys, "market keys differ in " + lang);
                }
            }
        }
    }
}
