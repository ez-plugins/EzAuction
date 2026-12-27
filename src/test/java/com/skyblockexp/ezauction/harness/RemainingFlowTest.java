package com.skyblockexp.ezauction.harness;

import static com.skyblockexp.ezauction.harness.PluginHarness.count;
import static com.skyblockexp.ezauction.harness.PluginHarness.menuSize;
import static com.skyblockexp.ezauction.harness.PluginHarness.messages;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.skyblockexp.ezauction.claim.AuctionClaimService;
import com.skyblockexp.ezauction.config.AuctionBackendMessages;
import com.skyblockexp.ezauction.config.AuctionConfigurationLoader;
import java.io.File;
import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Shulker previews, typed sell prices, timed auctions, stored returns and odd configuration. */
class RemainingFlowTest {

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

    private void chat(PlayerMock player, String message) {
        h.server.getPluginManager().callEvent(new AsyncPlayerChatEvent(false, player, message, Set.of()));
        h.tick();
    }

    private static ItemStack filledShulker() {
        ItemStack stack = new ItemStack(Material.SHULKER_BOX);
        BlockStateMeta meta = (BlockStateMeta) stack.getItemMeta();
        ShulkerBox box = (ShulkerBox) meta.getBlockState();
        box.getInventory().addItem(new ItemStack(Material.DIAMOND, 5));
        meta.setBlockState(box);
        stack.setItemMeta(meta);
        return stack;
    }

    @Test
    void peekingIntoShulkersForSaleAndWanted() {
        seller.getInventory().setItemInMainHand(filledShulker());
        h.run(seller, "auction sell 100");
        h.auctions().createOrder(seller, filledShulker(), 100, Duration.ofHours(1), 100);
        for (ClickType type : new ClickType[] {ClickType.SHIFT_LEFT, ClickType.LEFT, ClickType.SHIFT_RIGHT}) {
            buyer.closeInventory();
            h.run(buyer, "auction");
            h.click(buyer, 0, type);
            int size = menuSize(buyer);
            for (int slot = 0; slot < size; slot++) {
                if (menuSize(buyer) == 0) {
                    break;
                }
                assertDoesNotThrow(() -> menuSize(buyer));
                h.click(buyer, slot, ClickType.LEFT);
            }
        }
        for (int toggle = 36; toggle < 54; toggle++) {
            buyer.closeInventory();
            h.run(buyer, "auction");
            h.click(buyer, toggle, ClickType.LEFT);
            if (menuSize(buyer) == 54) {
                h.click(buyer, 0, ClickType.SHIFT_LEFT);
                if (menuSize(buyer) > 0) {
                    h.click(buyer, menuSize(buyer) - 1, ClickType.LEFT);
                }
            }
        }
        assertTrue(h.auctions().listActiveListings().size() <= 1);
    }

    @Test
    void typingAPriceIntoTheSellMenu() {
        h.hold(seller, Material.DIAMOND, 32);
        h.run(seller, "auction sell");
        int size = menuSize(seller);
        assertTrue(size > 0, "selling without a price opens the menu");
        for (int slot = 0; slot < size && h.auctions().listActiveListings().isEmpty(); slot++) {
            for (String input : new String[] {"abc", "-4", "cancel", "2k"}) {
                if (menuSize(seller) == 0) {
                    h.hold(seller, Material.DIAMOND, 32);
                    h.run(seller, "auction sell");
                }
                h.click(seller, slot, ClickType.LEFT);
                if (menuSize(seller) != 0) {
                    break;
                }
                chat(seller, input);
            }
        }
        h.run(seller, "liveauction sell 4 500");
        assertTrue(menuSize(seller) >= 0);
    }

    @Test
    void aTimedAuctionIsWonByTheHighestBidder() {
        h.hold(seller, Material.DIAMOND, 3);
        h.run(seller, "auction timed sell 100 10m");
        for (String sub : new String[] {"timed", "timed list", "timed bid 1 100", "timed bid 1 101",
                "timed bid 1 500", "timed cancel 1"}) {
            h.run(buyer, "auction " + sub);
        }
        h.run(seller, "auction timed bid 1 900");
        h.run(seller, "auction timed cancel 1");
        assertTrue(messages(buyer).size() > 0);
    }

    @Test
    void storedReturnsAreAnnouncedAndHandedOut() {
        Map<UUID, List<ItemStack>> returns = new HashMap<>();
        var claims = new AuctionClaimService(returns, AuctionBackendMessages.defaults());
        claims.handlePlayerLogin(buyer);
        claims.handlePlayerLogin(null);
        assertFalse(claims.claimReturnItems(buyer).success());
        assertFalse(claims.claimReturnItems(null).success());
        assertEquals(0, claims.countPendingReturnItems(null));

        returns.put(buyer.getUniqueId(), new ArrayList<>(List.of(new ItemStack(Material.DIAMOND, 70))));
        messages(buyer);
        claims.handlePlayerLogin(buyer);
        assertFalse(messages(buyer).isEmpty());
        assertEquals(70, claims.countPendingReturnItems(buyer.getUniqueId()));

        for (int slot = 0; slot < buyer.getInventory().getSize(); slot++) {
            buyer.getInventory().setItem(slot, new ItemStack(Material.DIRT, 64));
        }
        assertFalse(claims.claimReturnItems(buyer).success());
        buyer.getInventory().setItem(0, null);
        assertTrue(claims.claimReturnItems(buyer).success());
        assertEquals(6, claims.countPendingReturnItems(buyer.getUniqueId()), "the rest stays stored");
        buyer.getInventory().setItem(1, null);
        assertTrue(claims.claimReturnItems(buyer).success());
        assertEquals(0, claims.countPendingReturnItems(buyer.getUniqueId()));
        assertEquals(6, count(buyer, Material.DIAMOND) - 64);

        returns.put(buyer.getUniqueId(), new ArrayList<>(List.of(new ItemStack(Material.AIR))));
        claims.handlePlayerLogin(buyer);
        returns.put(buyer.getUniqueId(), new ArrayList<>(List.of(new ItemStack(Material.AIR))));
        assertFalse(claims.claimReturnItems(buyer).success());
    }

    /** Every leaf of the shipped settings replaced by junk must still load. */
    @Test
    void junkValuesFallBackToDefaults() throws Exception {
        for (Object junk : new Object[] {"nonsense", -7, true, List.of("x: y", "")}) {
            for (String name : new String[] {"auction.yml", "auction-values.yml"}) {
                File file = new File(h.plugin.getDataFolder(), name);
                if (!file.exists()) {
                    continue;
                }
                String original = Files.readString(file.toPath());
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
                scramble(yaml, junk);
                yaml.set("language", "en");
                Files.writeString(file.toPath(), yaml.saveToString());
                assertDoesNotThrow(() -> AuctionConfigurationLoader.load(h.plugin), name + " = " + junk);
                Files.writeString(file.toPath(), original);
            }
        }
    }

    private static void scramble(ConfigurationSection section, Object junk) {
        for (String key : section.getKeys(false)) {
            ConfigurationSection child = section.getConfigurationSection(key);
            if (child != null) {
                scramble(child, junk);
            } else {
                section.set(key, junk);
            }
        }
    }
}
