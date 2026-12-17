package com.skyblockexp.ezauction.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class AuctionRestrictionsTest {

    private static boolean ownsServer;

    @BeforeAll
    static void setUp() {
        ownsServer = !MockBukkit.isMocked();
        if (ownsServer) {
            MockBukkit.mock();
        }
    }

    @AfterAll
    static void tearDown() {
        if (ownsServer) {
            MockBukkit.unmock();
        }
    }

    @Test
    void defaultsBlockAdminItemsOnly() {
        AuctionRestrictions defaults = AuctionRestrictions.defaults();
        assertTrue(defaults.isBlacklisted(new ItemStack(Material.BEDROCK)));
        assertTrue(defaults.isBlacklisted(new ItemStack(Material.COMMAND_BLOCK)));
        assertFalse(defaults.isBlacklisted(new ItemStack(Material.DIAMOND)));
        assertFalse(defaults.priceLimitsEnabled());
        assertTrue(defaults.checkPrice(new ItemStack(Material.DIAMOND), 1_000_000_000D).isEmpty());
    }

    @Test
    void wildcardsAndDisabledBlacklist() {
        AuctionRestrictions wildcard = new AuctionRestrictions(true, Set.of("*_SPAWN_EGG", "minecraft:tnt"),
                List.of(), false, 0, Map.of());
        assertTrue(wildcard.isBlacklisted(new ItemStack(Material.CREEPER_SPAWN_EGG)));
        assertTrue(wildcard.isBlacklisted(new ItemStack(Material.TNT)));
        assertFalse(wildcard.isBlacklisted(new ItemStack(Material.STONE)));

        AuctionRestrictions disabled = new AuctionRestrictions(false, Set.of("TNT"), List.of(), false, 0, Map.of());
        assertFalse(disabled.isBlacklisted(new ItemStack(Material.TNT)));
    }

    @Test
    void enforcesTotalAndPerItemLimits() {
        AuctionRestrictions limits = new AuctionRestrictions(true, Set.of(), List.of(), true, 1000D,
                Map.of("DIAMOND", new AuctionRestrictions.PriceRange(10D, 100D)));
        ItemStack stack = new ItemStack(Material.DIAMOND, 4);

        assertEquals(AuctionRestrictions.PriceViolationType.ITEM_MINIMUM,
                limits.checkPrice(stack, 39D).orElseThrow().type());
        assertTrue(limits.checkPrice(stack, 40D).isEmpty());
        assertEquals(AuctionRestrictions.PriceViolationType.ITEM_MAXIMUM,
                limits.checkPrice(stack, 401D).orElseThrow().type());
        assertEquals(AuctionRestrictions.PriceViolationType.TOTAL_MAXIMUM,
                limits.checkPrice(new ItemStack(Material.STONE, 1), 1001D).orElseThrow().type());
        assertTrue(limits.checkPrice(new ItemStack(Material.STONE, 1), 1000D).isEmpty());
    }

    @Test
    void loadsFromYaml() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("blacklist.enabled", true);
        yaml.set("blacklist.materials", List.of("TNT"));
        yaml.set("price-limits.enabled", true);
        yaml.set("price-limits.maximum-price", 500.0);
        yaml.set("price-limits.items.DIAMOND.minimum", 5.0);

        AuctionRestrictions loaded = AuctionRestrictions.from(yaml);
        assertTrue(loaded.isBlacklisted(new ItemStack(Material.TNT)));
        assertFalse(loaded.isBlacklisted(new ItemStack(Material.BEDROCK)));
        assertEquals(500.0, loaded.maximumPrice());
        assertTrue(loaded.checkPrice(new ItemStack(Material.DIAMOND), 4D).isPresent());
        assertTrue(AuctionRestrictions.from(null).isBlacklisted(new ItemStack(Material.BEDROCK)));
    }
}
