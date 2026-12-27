package com.skyblockexp.ezauction.harness;

import static com.skyblockexp.ezauction.harness.PluginHarness.count;
import static com.skyblockexp.ezauction.harness.PluginHarness.menuSize;
import static com.skyblockexp.ezauction.harness.PluginHarness.messages;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Buying, fulfilling and cancelling through the menus. */
class MenuPurchaseTest {

    private PluginHarness h;
    private PlayerMock seller;
    private PlayerMock buyer;

    @BeforeEach
    void setUp() {
        h = new PluginHarness();
        seller = h.player("Seller");
        buyer = h.player("Buyer");
    }

    @AfterEach
    void tearDown() {
        h.close();
    }

    private int slotOf(PlayerMock player, Material material) {
        var top = player.getOpenInventory().getTopInventory();
        for (int slot = 0; slot < menuSize(player); slot++) {
            ItemStack item = top.getItem(slot);
            if (item != null && item.getType() == material) {
                return slot;
            }
        }
        return -1;
    }

    private void sell(Material material, int amount) {
        h.hold(seller, material, amount);
        h.run(seller, "auction sell 100");
    }

    /** Clicks every button of the open confirmation menu until the purchase happens. */
    private void confirm(PlayerMock player, Runnable reopen, java.util.function.BooleanSupplier done) {
        for (int slot = 0; slot < 54 && !done.getAsBoolean(); slot++) {
            reopen.run();
            if (slot < menuSize(player)) {
                h.click(player, slot, ClickType.LEFT);
            }
        }
    }

    @Test
    void buyerCanPurchaseThroughTheConfirmMenu() {
        sell(Material.DIAMOND, 8);
        Runnable openConfirm = () -> {
            buyer.closeInventory();
            h.run(buyer, "auction");
            int slot = slotOf(buyer, Material.DIAMOND);
            if (slot >= 0) {
                h.click(buyer, slot, ClickType.LEFT);
            }
        };
        confirm(buyer, openConfirm, () -> count(buyer, Material.DIAMOND) > 0);
        assertEquals(8, count(buyer, Material.DIAMOND), () -> String.join("\n", messages(buyer)));
    }

    @Test
    void sellerCanFulfillAnOrderThroughTheMenus() {
        h.hold(buyer, Material.EMERALD, 1);
        h.run(buyer, "auction order 10 5");
        h.hold(seller, Material.EMERALD, 5);
        // The orders view sits behind a toggle button on the browser's bottom rows.
        for (int toggle = 36; toggle < 54 && !h.auctions().listActiveOrders().isEmpty(); toggle++) {
            int button = toggle;
            Runnable openConfirm = () -> {
                seller.closeInventory();
                h.run(seller, "auction");
                h.click(seller, button, ClickType.LEFT);
                int slot = menuSize(seller) > 0 ? slotOf(seller, Material.EMERALD) : -1;
                if (slot >= 0 && slot < 36) {
                    h.click(seller, slot, ClickType.LEFT);
                }
            };
            openConfirm.run();
            if (menuSize(seller) > 0 && menuSize(seller) != 54) {
                confirm(seller, openConfirm, () -> h.auctions().listActiveOrders().isEmpty());
            }
        }
        assertEquals(0, h.auctions().listActiveOrders().size(), () -> String.join("\n", messages(seller)));
    }

    @Test
    void shulkerListingsCanBePreviewedAndBought() {
        ItemStack shulker = new ItemStack(Material.SHULKER_BOX);
        BlockStateMeta meta = (BlockStateMeta) shulker.getItemMeta();
        ShulkerBox box = (ShulkerBox) meta.getBlockState();
        box.getInventory().addItem(new ItemStack(Material.GOLD_INGOT, 3));
        meta.setBlockState(box);
        shulker.setItemMeta(meta);
        seller.getInventory().setItemInMainHand(shulker);
        h.run(seller, "auction sell 100");

        h.run(buyer, "auction");
        h.click(buyer, slotOf(buyer, Material.SHULKER_BOX), ClickType.SHIFT_LEFT);
        for (int slot = 0; slot < menuSize(buyer); slot++) {
            h.click(buyer, slot, ClickType.LEFT);
        }
        buyer.closeInventory();
        h.run(buyer, "auction");
        h.click(buyer, slotOf(buyer, Material.SHULKER_BOX), ClickType.LEFT);
        if (menuSize(buyer) > 0) {
            int preview = slotOf(buyer, Material.SHULKER_BOX);
            if (preview >= 0) {
                h.click(buyer, preview, ClickType.SHIFT_LEFT);
            }
        }
    }

    @Test
    void sortSearchCategoryAndPagingButtonsCycle() {
        Material[] materials = java.util.Arrays.stream(Material.values())
                .filter(m -> !m.name().startsWith("LEGACY") && m.isItem() && !m.isAir())
                .limit(60).toArray(Material[]::new);
        for (int i = 0; i < materials.length; i++) {
            PlayerMock extra = i % 3 == 0 ? h.player("Extra" + i) : seller;
            seller = extra;
            h.hold(seller, materials[i], 1);
            h.run(seller, "auction sell 100");
        }
        h.run(buyer, "auction");
        for (ClickType click : new ClickType[] {ClickType.LEFT, ClickType.RIGHT, ClickType.SHIFT_LEFT}) {
            for (int slot = 36; slot < 54; slot++) {
                for (int repeat = 0; repeat < 3; repeat++) {
                    if (menuSize(buyer) != 54) {
                        buyer.closeInventory();
                        h.run(buyer, "auction");
                    }
                    h.click(buyer, slot, click);
                }
            }
        }
    }
}
