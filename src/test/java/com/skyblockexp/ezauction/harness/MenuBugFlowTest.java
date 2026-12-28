package com.skyblockexp.ezauction.harness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.skyblockexp.ezauction.model.AuctionOrder;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Regressions for menu and command bugs found by playing the plugin in-game. */
class MenuBugFlowTest {

    private PluginHarness h;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        h = new PluginHarness();
        player = h.player("Player");
    }

    @AfterEach
    void tearDown() {
        h.close();
    }

    private String title() {
        return player.getOpenInventory().getTitle();
    }

    private Inventory menu() {
        return player.getOpenInventory().getTopInventory();
    }

    @Test
    void historyTabsKeepWorkingAfterSwitching() {
        h.run(player, "auctionhistory");

        h.click(player, 50, ClickType.LEFT);
        assertTrue(title().contains("Purchases"), title());
        h.click(player, 48, ClickType.LEFT);
        assertTrue(title().contains("Sales"), title());
        h.click(player, 50, ClickType.LEFT);
        assertTrue(title().contains("Purchases"), title());
    }

    @Test
    void historyBackButtonOpensTheBrowser() {
        h.run(player, "auctionhistory");

        h.click(player, 45, ClickType.LEFT);

        assertTrue(!title().contains("History"), title());
        assertEquals(54, PluginHarness.menuSize(player));
    }

    @Test
    void orderCommandWithArgumentsCreatesTheOrder() {
        h.hold(player, Material.ENDER_PEARL, 1);

        h.run(player, "order 100 16");

        assertEquals(1, h.auctions().listActiveOrders().size());
        AuctionOrder order = h.auctions().listActiveOrders().get(0);
        assertEquals(1600.0D, order.offeredPrice());
        assertEquals(100.0D, order.pricePerItem());
        assertEquals(16, order.quantity());
    }

    @Test
    void pricePerItemIsTheTotalDividedByTheQuantity() {
        AuctionOrder order = new AuctionOrder("id", UUID.randomUUID(), 3200.0D, Long.MAX_VALUE,
                new ItemStack(Material.ENDER_PEARL, 32), 3200.0D);

        assertEquals(100.0D, order.pricePerItem());
    }

    @Test
    void sellMenuShowsBothThePriceAndTheAmount() {
        h.hold(player, Material.DIAMOND, 8);

        h.run(player, "auction sell");

        assertEquals(Material.SUNFLOWER, menu().getItem(13).getType());
        assertEquals(Material.CHEST, menu().getItem(20).getType());
    }

    @Test
    void fulfillingAnOrderIsNotCalledAPurchase() {
        PlayerMock buyer = h.player("Buyer");
        h.hold(buyer, Material.EMERALD, 1);
        h.run(buyer, "order 10 5");
        h.hold(player, Material.EMERALD, 5);
        h.run(player, "auction");

        // The orders view sits behind a toggle button on the browser's bottom rows.
        for (int toggle = 36; toggle < 54 && !title().startsWith("\u00a72Confirm"); toggle++) {
            player.closeInventory();
            h.run(player, "auction");
            h.click(player, toggle, ClickType.LEFT);
            for (int slot = 0; slot < 36 && PluginHarness.menuSize(player) == 54; slot++) {
                ItemStack item = menu().getItem(slot);
                if (item != null && item.getType() == Material.EMERALD) {
                    h.click(player, slot, ClickType.LEFT);
                    break;
                }
            }
        }

        assertTrue(title().contains("Confirm Fulfillment"), title());
    }
}
