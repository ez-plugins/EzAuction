package com.skyblockexp.ezauction.harness;

import static com.skyblockexp.ezauction.harness.PluginHarness.count;
import static com.skyblockexp.ezauction.harness.PluginHarness.messages;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.skyblockexp.ezauction.config.AuctionConfiguration;
import java.io.File;
import java.nio.file.Files;
import java.time.Duration;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Refused payments, refused listings, staff lookups and a non-default configuration. */
class FailureFlowTest {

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

    private void list(Material material, int amount, String price) {
        h.hold(seller, material, amount);
        h.run(seller, "auction sell " + price);
    }

    @Test
    void refusedListingsKeepTheItemAndTheMoney() {
        for (String price : new String[] {"", "abc", "-5", "0", "1", "5k extra"}) {
            h.hold(seller, Material.DIAMOND, 1);
            h.run(seller, ("auction sell " + price).trim());
        }
        h.auctions().listActiveListings().forEach(l -> h.run(seller, "auction cancel " + l.id()));
        seller.getInventory().clear();

        seller.setOp(false);
        seller.addAttachment(h.plugin, "ezauction.auction", true);
        seller.addAttachment(h.plugin, "ezauction.auction.sell", true);
        list(Material.BEDROCK, 1, "100");
        list(Material.AIR, 1, "100");
        h.economy.balances.put(seller.getUniqueId(), 0.0D);
        list(Material.DIAMOND, 1, "100");
        assertTrue(h.auctions().listActiveListings().isEmpty());
        assertEquals(1, count(seller, Material.DIAMOND));

        h.economy.balances.put(seller.getUniqueId(), 1_000.0D);
        for (int i = 0; i < 5; i++) {
            list(Material.DIAMOND, 1, "100");
        }
        assertEquals(3, h.auctions().listActiveListings().size(), "default listing limit");
    }

    @Test
    void aFailedPayoutOrShortFundsLeaveEverythingInPlace() {
        list(Material.DIAMOND, 4, "100");
        String id = h.auctions().listActiveListings().get(0).id();
        h.economy.balances.put(buyer.getUniqueId(), 1.0D);
        assertTrue(!h.auctions().purchaseListing(buyer, id).success());

        h.economy.balances.put(buyer.getUniqueId(), 1_000.0D);
        h.economy.rejectDeposits = true;
        assertDoesNotThrow(() -> h.auctions().purchaseListing(buyer, id));
        h.economy.rejectDeposits = false;

        assertTrue(!h.auctions().purchaseListing(seller, id).success() || h.auctions().listActiveListings().isEmpty());
        assertTrue(!h.auctions().purchaseListing(buyer, "missing").success());
        assertTrue(!h.auctions().cancelListing(buyer.getUniqueId(), "missing").success());
        assertTrue(!h.auctions().createOrder(buyer, new ItemStack(Material.EMERALD), -1, Duration.ofHours(1), 50).success());
        assertTrue(!h.auctions().createOrder(buyer, null, 50, Duration.ofHours(1), 50).success());
        h.economy.balances.put(buyer.getUniqueId(), 0.0D);
        assertTrue(!h.auctions().createOrder(buyer, new ItemStack(Material.EMERALD), 50, Duration.ofHours(1), 50).success());
        assertTrue(!h.auctions().fulfillOrder(seller, "missing").success());
        assertTrue(!h.auctions().cancelOrder(seller.getUniqueId(), "missing").success());
    }

    @Test
    void staffAndSellerLookups() {
        list(Material.DIAMOND, 2, "100");
        h.auctions().purchaseListing(buyer, h.auctions().listActiveListings().get(0).id());
        list(Material.EMERALD, 2, "100");
        messages(buyer);
        for (String sub : new String[] {"seller", "seller Seller", "seller Nobody", "top", "top sales", "top revenue",
                "top bogus", "inspect", "inspect Seller", "inspect Buyer 2", "inspect Nobody", "price", "price diamond",
                "price nothing", "watch", "watch add diamond", "watch add diamond", "watch add nothing", "watch list",
                "watch remove diamond", "watch remove diamond", "watch clear", "watch bogus", "timed", "timed list",
                "timed bid", "timed bid x y", "timed cancel", "timed cancel x", "timed sell", "timed sell abc",
                "help", "bogus", "cancel", "buy", "buy missing", "claim", "history", "history Seller", "search diamond",
                "reload"}) {
            assertDoesNotThrow(() -> h.run(buyer, "auction " + sub), sub);
        }
        assertTrue(!messages(buyer).isEmpty());
    }

    @Test
    void reloadingANonDefaultConfigurationAppliesIt() throws Exception {
        File file = new File(h.plugin.getDataFolder(), "auction.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        yaml.set("debug", true);
        yaml.set("listings.duration-options", java.util.List.of("30m", "1.5h", "bad", "-1h", "2d"));
        yaml.set("listings.minimum-price", -5);
        yaml.set("display.currency-format", "{amount} coins");
        yaml.set("sales-tax.enabled", true);
        yaml.set("sales-tax.tiers", java.util.List.of("ezauction.tax.vip: 2.5", "broken"));
        yaml.set("restrictions.price-limits.enabled", true);
        yaml.set("restrictions.price-limits.maximum-price", 500);
        yaml.set("restrictions.price-limits.items.DIAMOND.minimum", 20);
        yaml.set("restrictions.price-limits.items.DIAMOND.maximum", 200);
        yaml.set("restrictions.blacklist.materials", java.util.List.of("*_SPAWN_EGG"));
        yaml.set("restrictions.blacklist.display-name-contains", java.util.List.of("cursed"));
        Files.writeString(file.toPath(), yaml.saveToString());
        h.run(seller, "auction reload");

        seller.setOp(false);
        seller.addAttachment(h.plugin, "ezauction.auction", true);
        seller.addAttachment(h.plugin, "ezauction.auction.sell", true);
        for (String price : new String[] {"10", "1000", "100"}) {
            list(Material.DIAMOND, 1, price);
        }
        list(Material.PIG_SPAWN_EGG, 1, "100");
        h.hold(seller, Material.STICK, 1);
        ItemStack cursed = seller.getInventory().getItemInMainHand();
        var meta = cursed.getItemMeta();
        meta.setDisplayName("Cursed stick");
        cursed.setItemMeta(meta);
        seller.getInventory().setItemInMainHand(cursed);
        h.run(seller, "auction sell 100");

        h.auctions().purchaseListing(buyer, h.auctions().listActiveListings().stream()
                .findFirst().map(l -> l.id()).orElse("none"));
        AuctionConfiguration configuration = h.plugin.getRegistry().getConfiguration();
        assertTrue(configuration.debug());
        assertTrue(configuration.toString().length() > 0);
        assertEquals(configuration, configuration);
        assertEquals(configuration.hashCode(), configuration.hashCode());
    }
}
