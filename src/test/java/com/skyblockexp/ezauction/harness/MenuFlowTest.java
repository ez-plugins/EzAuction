package com.skyblockexp.ezauction.harness;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.DragType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Clicks every slot of every menu, including the menus those clicks lead to. */
class MenuFlowTest {

    private static final List<String> OPENERS = List.of("auction", "auction sell", "auction order", "order",
            "orders", "auction history", "auctionhistory", "auction claim", "liveauction", "liveauction sell",
            "auction timed", "bid", "auction team", "auction search diamond");

    private static final List<ClickType> CLICKS =
            List.of(ClickType.LEFT, ClickType.RIGHT, ClickType.SHIFT_LEFT, ClickType.SHIFT_RIGHT);

    private PluginHarness h;
    private PlayerMock viewer;
    private PlayerMock seller;

    @BeforeEach
    void setUp() {
        h = new PluginHarness();
        viewer = h.player("Viewer");
        seller = h.player("Seller");
        for (Material material : List.of(Material.DIAMOND, Material.OAK_LOG, Material.IRON_SWORD,
                Material.COOKED_BEEF)) {
            h.hold(seller, material, 1);
            h.run(seller, "auction sell 100");
        }
        h.hold(seller, Material.EMERALD, 1);
        h.run(seller, "auction order 50 3");
        h.hold(seller, Material.GOLD_INGOT, 5);
        h.run(seller, "auction timed sell 10 1h");
        h.hold(viewer, Material.APPLE, 10);
        h.run(viewer, "auction sell 20");
        h.hold(viewer, Material.BREAD, 10);
        h.run(viewer, "auction order 20 2");
    }

    @AfterEach
    void tearDown() {
        h.close();
    }

    private void restock() {
        viewer.getInventory().clear();
        h.hold(viewer, Material.EMERALD, 32);
        viewer.getInventory().addItem(new ItemStack(Material.DIAMOND, 32));
    }

    private void open(String command) {
        viewer.closeInventory();
        restock();
        h.run(viewer, command);
    }

    @Test
    void everySlotOfEveryMenuCanBeClicked() {
        for (String opener : OPENERS) {
            open(opener);
            int size = PluginHarness.menuSize(viewer);
            for (ClickType click : CLICKS) {
                for (int slot = 0; slot < Math.min(size, 54); slot++) {
                    open(opener);
                    if (slot >= PluginHarness.menuSize(viewer)) {
                        continue;
                    }
                    int clicked = slot;
                    assertDoesNotThrow(() -> h.click(viewer, clicked, click), opener + " slot " + slot);
                    // one level deeper: whatever menu that click led to
                    if (click == ClickType.LEFT) {
                        clickThrough(opener, clicked);
                    }
                }
            }
        }
    }

    private void clickThrough(String opener, int first) {
        int size = PluginHarness.menuSize(viewer);
        for (int second = 0; second < Math.min(size, 54); second++) {
            open(opener);
            h.click(viewer, first, ClickType.LEFT);
            if (second >= PluginHarness.menuSize(viewer)) {
                continue;
            }
            int slot = second;
            assertDoesNotThrow(() -> h.click(viewer, slot, ClickType.LEFT), opener + " " + first + " > " + slot);
        }
    }

    @Test
    void clicksInTheOwnInventoryDragsAndClosesAreHandled() {
        for (String opener : OPENERS) {
            open(opener);
            var view = viewer.getOpenInventory();
            int top = PluginHarness.menuSize(viewer);
            if (top == 0) {
                continue;
            }
            for (int slot = top; slot < Math.min(view.countSlots(), top + 36); slot += 3) {
                open(opener);
                int clicked = slot;
                assertDoesNotThrow(() -> h.click(viewer, clicked, ClickType.SHIFT_LEFT), opener);
                assertDoesNotThrow(() -> h.click(viewer, clicked, ClickType.LEFT), opener);
            }
            open(opener);
            assertDoesNotThrow(() -> h.server.getPluginManager().callEvent(new InventoryDragEvent(
                    viewer.getOpenInventory(), null, new ItemStack(Material.STONE), false,
                    java.util.Map.of(0, new ItemStack(Material.STONE)))), opener);
            assertDoesNotThrow(() -> h.server.getPluginManager()
                    .callEvent(new InventoryCloseEvent(viewer.getOpenInventory())), opener);
            h.tick();
        }
    }
}
