package com.skyblockexp.ezauction.harness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** A reload must not drop anything from memory that it cannot save and read back. */
class ReloadSafetyTest {

    private PluginHarness h;
    private PlayerMock seller;

    @BeforeEach
    void start() {
        h = new PluginHarness();
        seller = h.player("Seller");
        h.hold(seller, Material.DIAMOND, 1);
        h.run(seller, "auction sell 100");
        PluginHarness.messages(seller);
    }

    @AfterEach
    void stop() {
        h.close();
    }

    private File data(String name) {
        return new File(h.plugin.getDataFolder(), name);
    }

    /** A non-empty directory where a file belongs makes every write to it fail. */
    private void block(String name) throws Exception {
        // The listing made in setUp is written in the background and may recreate the file once.
        for (int attempt = 1; ; attempt++) {
            Thread.sleep(200L);
            Files.deleteIfExists(data(name).toPath());
            try {
                Files.createDirectories(data(name).toPath().resolve("blocked"));
                return;
            } catch (java.nio.file.FileAlreadyExistsException ex) {
                if (attempt == 5) {
                    throw ex;
                }
            }
        }
    }

    private void assertReloadRefused() {
        var before = h.auctions();

        h.run(seller, "auction reload");

        assertSame(before, h.auctions());
        assertEquals(1, h.auctions().listActiveListings().size());
        assertTrue(h.plugin.isEnabled());
        assertTrue(PluginHarness.messages(seller).stream().anyMatch(m -> m.contains("Failed to reload")));
    }

    @Test
    void refusesWhenListingsCannotBeSaved() throws Exception {
        block("auction-listings.yml");
        assertReloadRefused();
    }

    @Test
    void refusesWhenPendingReturnsCannotBeSaved() throws Exception {
        block("auction-returns.yml");
        assertReloadRefused();
    }

    @Test
    void refusesWhenHistoryCannotBeSaved() throws Exception {
        block("auction-history.yml");
        assertReloadRefused();
    }

    @Test
    void refusesWhenMarketDataCannotBeSaved() throws Exception {
        block("watchlist.yml.tmp");
        assertReloadRefused();
    }

    @Test
    void refusesToSwitchStorageWhileRunning() throws Exception {
        File file = data("auction-storage.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        yaml.set("type", "mysql");
        yaml.save(file);
        assertReloadRefused();
    }

    @Test
    void reloadsAgainOnceTheProblemIsGone() throws Exception {
        block("auction-listings.yml");
        assertReloadRefused();
        Files.delete(data("auction-listings.yml").toPath().resolve("blocked"));
        Files.delete(data("auction-listings.yml").toPath());

        h.run(seller, "auction reload");

        assertEquals(1, h.auctions().listActiveListings().size());
        assertTrue(PluginHarness.messages(seller).stream().anyMatch(m -> m.contains("reloaded successfully")));
    }
}
