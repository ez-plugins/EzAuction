package com.skyblockexp.ezauction.hologram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.skyblockexp.ezauction.harness.PluginHarness;
import java.io.File;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class AuctionHologramOrdersOnlyTest {

    private PluginHarness h;
    private PlayerMock admin;

    @BeforeEach
    void start() {
        h = new PluginHarness();
        admin = h.player("Admin");
    }

    @AfterEach
    void stop() {
        setOrdersOnly(false);
        h.close();
    }

    private void setOrdersOnly(boolean enabled) {
        try {
            File file = new File(h.plugin.getDataFolder(), "orders-only.yml");
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            yaml.set("orders-only-mode", enabled);
            yaml.save(file);
            com.skyblockexp.ezauction.config.OrdersOnlyConfig.load(h.plugin);
        } catch (java.io.IOException ex) {
            throw new AssertionError(ex);
        }
    }

    private TextDisplay only() {
        return admin.getWorld().getEntitiesByClass(TextDisplay.class).iterator().next();
    }

    private String text() {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(only().text());
    }

    private void refresh() {
        h.server.getPluginManager().callEvent(
                new EntitiesLoadEvent(admin.getLocation().getChunk(), java.util.List.of(only())));
    }

    @Test
    void blanksListingHologramsUntilTheModeIsOffAgain() {
        h.run(admin, "auctionhologram listings");
        assertTrue(text().contains("Active Listings"));

        setOrdersOnly(true);
        refresh();
        assertEquals("", text());

        setOrdersOnly(false);
        refresh();
        assertTrue(text().contains("Active Listings"));
    }

    @Test
    void refusesToPlaceListingHologramsButKeepsOrderHolograms() {
        setOrdersOnly(true);
        PluginHarness.messages(admin);

        h.run(admin, "auctionhologram expiring");
        assertTrue(admin.getWorld().getEntitiesByClass(TextDisplay.class).isEmpty());
        assertTrue(PluginHarness.messages(admin).stream().anyMatch(m -> m.contains("Only buy orders")));

        h.run(admin, "auctionhologram orders");
        assertNotEquals("", text());
    }
}
