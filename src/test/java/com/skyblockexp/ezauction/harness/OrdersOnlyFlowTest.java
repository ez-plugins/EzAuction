package com.skyblockexp.ezauction.harness;

import static com.skyblockexp.ezauction.harness.PluginHarness.count;
import static com.skyblockexp.ezauction.harness.PluginHarness.menuSize;
import static com.skyblockexp.ezauction.harness.PluginHarness.messages;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.skyblockexp.ezauction.config.OrdersOnlyConfig;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** With {@code orders-only-mode} on, only buy orders work. */
class OrdersOnlyFlowTest {

    private static final String DISABLED = "Only buy orders are available";

    private PluginHarness h;
    private PlayerMock seller;
    private PlayerMock buyer;

    @BeforeEach
    void setUp() throws Exception {
        h = new PluginHarness();
        seller = h.player("Seller");
        buyer = h.player("Buyer");
    }

    @AfterEach
    void tearDown() throws Exception {
        // The flag is static: leave it off for the tests that do not boot the plugin.
        writeMode(false);
        OrdersOnlyConfig.load(h.plugin);
        h.close();
    }

    private void writeMode(boolean enabled) throws Exception {
        Files.writeString(new File(h.plugin.getDataFolder(), "orders-only.yml").toPath(),
                "orders-only-mode: " + enabled + "\n");
    }

    private void ordersOnly(boolean enabled) throws Exception {
        writeMode(enabled);
        h.run(seller, "auction reload");
        messages(seller);
    }

    private void sell(Material material, int amount) {
        h.hold(seller, material, amount);
        h.run(seller, "auction sell 100");
    }

    /** Slot of the first item of the given material in the open menu, or -1. */
    private int slotOf(PlayerMock player, Material material) {
        for (int slot = 0; slot < menuSize(player); slot++) {
            ItemStack item = player.getOpenInventory().getTopInventory().getItem(slot);
            if (item != null && item.getType() == material) {
                return slot;
            }
        }
        return -1;
    }

    @ParameterizedTest
    @ValueSource(strings = {"auction", "auction sell 100", "auction sell", "auction search diamond",
            "auction team", "auction live", "auction timed", "auction price", "auction watch",
            "liveauction", "liveauction sell", "bid", "bid 500"})
    void blocksEverythingExceptBuyOrders(String command) throws Exception {
        ordersOnly(true);
        h.hold(seller, Material.DIAMOND, 1);
        int before = menuSize(seller);

        h.run(seller, command);

        assertTrue(messages(seller).stream().anyMatch(m -> m.contains(DISABLED)), command);
        assertEquals(before, menuSize(seller), "no menu opens for " + command);
        assertTrue(h.auctions().listActiveListings().isEmpty(), command);
        assertEquals(1, count(seller, Material.DIAMOND), command);
    }

    @Test
    void bothWaysOfPlacingAnOrderStillWork() throws Exception {
        ordersOnly(true);
        h.hold(buyer, Material.EMERALD, 1);

        h.run(buyer, "auction order 10 5");
        assertEquals(1, h.auctions().listActiveOrders().size());

        h.run(buyer, "order");
        assertTrue(menuSize(buyer) > 0);
    }

    @Test
    void ordersOpensAMenuWhereOrdersCanBeFulfilledAndListingsNeverShow() throws Exception {
        sell(Material.DIAMOND, 1);
        ordersOnly(true);
        h.hold(buyer, Material.EMERALD, 1);
        h.run(buyer, "auction order 10 5");
        h.hold(seller, Material.EMERALD, 5);

        h.run(seller, "orders");
        assertEquals(-1, slotOf(seller, Material.DIAMOND), "listings must stay hidden");
        assertEquals(-1, slotOf(seller, Material.BEACON), "no live auction button");
        int order = slotOf(seller, Material.EMERALD);
        assertTrue(order >= 0, "the order is shown");

        for (int slot = 0; slot < 54 && !h.auctions().listActiveOrders().isEmpty(); slot++) {
            seller.closeInventory();
            h.run(seller, "orders");
            h.click(seller, order, ClickType.LEFT);
            if (slot < menuSize(seller)) {
                h.click(seller, slot, ClickType.LEFT);
            }
        }

        assertTrue(h.auctions().listActiveOrders().isEmpty());
        // The one held while ordering plus the five delivered.
        assertEquals(6, count(buyer, Material.EMERALD));
        assertEquals(1, h.auctions().listActiveListings().size());
    }

    @Test
    void ownListingsAndOrdersCanStillBeCancelled() throws Exception {
        sell(Material.DIAMOND, 3);
        ordersOnly(true);
        h.hold(seller, Material.EMERALD, 1);
        h.run(seller, "auction order 10 5");
        String listing = h.auctions().listActiveListings().get(0).id();
        String order = h.auctions().listActiveOrders().get(0).id();

        h.run(seller, "auction cancel " + listing);
        h.run(seller, "auction cancel " + order);

        assertTrue(h.auctions().listActiveListings().isEmpty());
        assertTrue(h.auctions().listActiveOrders().isEmpty());
        assertEquals(3, count(seller, Material.DIAMOND));
    }

    @Test
    void tabCompletionOffersOnlyWhatWorks() throws Exception {
        ordersOnly(true);

        var command = h.plugin.getCommand("auction");
        List<String> offered = command.getTabCompleter().onTabComplete(seller, command, "auction", new String[] {""});

        assertTrue(offered.contains("order"));
        assertFalse(offered.contains("sell"));
        assertFalse(offered.contains("timed"));
    }

    @Test
    void turningTheModeOffRestoresSelling() throws Exception {
        ordersOnly(true);
        ordersOnly(false);

        sell(Material.DIAMOND, 1);

        assertEquals(1, h.auctions().listActiveListings().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "es", "nl", "zh"})
    void everyLanguageExplainsTheMode(String language) throws Exception {
        var stream = getClass().getResourceAsStream("/messages/messages_" + language + ".yml");
        assertNotNull(stream);
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            assertNotNull(YamlConfiguration.loadConfiguration(reader).getString("general.orders-only"));
        }
    }
}
