package com.skyblockexp.ezauction.harness;

import static com.skyblockexp.ezauction.harness.PluginHarness.count;
import static com.skyblockexp.ezauction.harness.PluginHarness.menuSize;
import static com.skyblockexp.ezauction.harness.PluginHarness.messages;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.skyblockexp.ezauction.integration.DiscordWebhookNotifier;
import com.skyblockexp.ezauction.market.MarketService;
import com.skyblockexp.ezauction.placeholder.EzAuctionPlaceholderExpansion;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Player journeys through the features around plain buying and selling. */
class FeatureFlowTest {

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

    private void list(Material material, int amount, int price) {
        h.hold(seller, material, amount);
        h.run(seller, "auction sell " + price);
    }

    private void chat(PlayerMock player, String message) {
        h.server.getPluginManager().callEvent(new AsyncPlayerChatEvent(false, player, message, Set.of()));
        h.tick();
    }

    private MarketService market() {
        try {
            var field = h.plugin.getRegistry().getClass().getDeclaredField("market");
            field.setAccessible(true);
            return (MarketService) field.get(h.plugin.getRegistry());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void fill(PlayerMock player) {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.DIRT, 64));
        }
    }

    /** Presses a slot of the bid menu, reopening it first if the previous press closed it. */
    private void pressBidMenu(int slot) {
        if (menuSize(buyer) != 54) {
            h.run(buyer, "bid");
        }
        h.click(buyer, slot, ClickType.LEFT);
    }

    @Test
    void biddingThroughTheMenuAndChatUntilTheAuctionEnds() {
        list(Material.DIAMOND, 4, 100);
        h.server.getScheduler().performTicks(201L);
        String id = h.live().getActiveAuctions().iterator().next().listing().id();

        h.run(buyer, "bid");
        for (int slot = 0; slot < menuSize(buyer); slot++) {
            h.click(buyer, slot, ClickType.LEFT);
            if (menuSize(buyer) == 0) {
                break;
            }
        }
        h.run(buyer, "bid select " + id);
        h.run(buyer, "bid");
        for (int slot : new int[] {28, 29, 30, 31}) {
            pressBidMenu(slot);
        }
        assertTrue(h.live().getActiveAuction(id).orElseThrow().hasBids());

        for (String input : new String[] {"cancel", "", "nonsense", "5k", "1"}) {
            pressBidMenu(33);
            chat(buyer, input);
        }
        assertEquals(5_000.0D, h.live().getActiveAuction(id).orElseThrow().currentBid(), 1e-9);

        h.run(buyer, "bid");
        h.server.getScheduler().performTicks(45L);
        for (String sub : new String[] {"6k", "abc", "-5", "1", "notify", "notify off", "notify on", "notify bogus",
                "notify display", "notify display ACTION_BAR", "notify display CHAT", "mutechat", "mutechat on",
                "mutechat off", "mutechat bogus", "select", "select nope", "leave", "leave"}) {
            h.run(buyer, "bid " + sub);
        }
        h.run(buyer, "bid select " + id);
        h.run(buyer, "bid");
        h.server.getScheduler().performTicks(20L * 180);
        assertEquals(4, count(buyer, Material.DIAMOND));
        assertDoesNotThrow(() -> h.run(buyer, "bid"));
    }

    @Test
    void claimingStoredItemsFromTheClaimMenu() {
        list(Material.DIAMOND, 8, 100);
        String id = h.auctions().listActiveListings().get(0).id();
        fill(seller);
        h.run(seller, "auction cancel " + id);
        assertEquals(8, h.auctions().countPendingReturnItems(seller.getUniqueId()));

        int claimButton = -1;
        for (int slot = 0; slot < 54 && claimButton < 0; slot++) {
            seller.closeInventory();
            h.run(seller, "auction");
            h.click(seller, slot, ClickType.LEFT);
            if (menuSize(seller) == 54
                    && seller.getOpenInventory().getTopInventory().getItem(0) != null
                    && seller.getOpenInventory().getTopInventory().getItem(0).getType() == Material.DIAMOND) {
                claimButton = slot;
            }
        }
        assertTrue(claimButton >= 0, "the browser offers the claim menu while items are waiting");

        h.click(seller, 49, ClickType.LEFT);
        assertEquals(8, h.auctions().countPendingReturnItems(seller.getUniqueId()), "no room, nothing lost");
        seller.getInventory().clear();
        h.click(seller, 20, ClickType.LEFT);
        h.click(seller, 49, ClickType.LEFT);
        assertEquals(8, count(seller, Material.DIAMOND));
        assertEquals(0, h.auctions().countPendingReturnItems(seller.getUniqueId()));
    }

    @Test
    void searchingAndSortingTheBrowser() {
        list(Material.DIAMOND, 1, 100);
        h.hold(seller, Material.DIAMOND_SWORD, 1);
        ItemStack sword = seller.getInventory().getItemInMainHand();
        sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 3);
        seller.getInventory().setItemInMainHand(sword);
        h.run(seller, "auction sell 200");

        int searchButton = -1;
        for (int slot = 36; slot < 54 && searchButton < 0; slot++) {
            buyer.closeInventory();
            messages(buyer);
            h.run(buyer, "auction");
            h.click(buyer, slot, ClickType.LEFT);
            if (menuSize(buyer) == 0 && messages(buyer).stream().anyMatch(m -> m.toLowerCase().contains("search"))) {
                searchButton = slot;
            }
        }
        assertTrue(searchButton >= 0, "the browser has a search button");
        for (String query : new String[] {"diamond", "sharpness iii", "sharpness 3", "x".repeat(80), "cancel",
                "clear", "clear", "&a"}) {
            if (menuSize(buyer) == 0 && query.equals("diamond")) {
                chat(buyer, query);
                continue;
            }
            h.click(buyer, searchButton, ClickType.LEFT);
            chat(buyer, query);
        }
        h.click(buyer, searchButton, ClickType.LEFT);
        chat(buyer, "sword");
        h.click(buyer, searchButton, ClickType.RIGHT);
        h.click(buyer, searchButton, ClickType.RIGHT);
        for (int slot = 36; slot < 54; slot++) {
            if (menuSize(buyer) != 54) {
                h.run(buyer, "auction");
            }
            h.click(buyer, slot, ClickType.RIGHT);
        }
        assertEquals(2, h.auctions().listActiveListings().size(), "browsing changes nothing");
    }

    @Test
    void giftingFeaturingAndRelisting() {
        h.hold(seller, Material.EMERALD, 10);
        for (String sub : new String[] {"gift", "gift Nobody", "gift Seller", "gift confirm", "gift Buyer abc",
                "gift Buyer 99"}) {
            h.run(seller, "auction " + sub);
        }
        h.run(seller, "auction gift Buyer 4");
        h.run(seller, "auction gift confirm");
        assertEquals(4, count(buyer, Material.EMERALD));
        assertEquals(6, count(seller, Material.EMERALD));

        h.run(seller, "auction gift Buyer");
        seller.getInventory().clear();
        h.run(seller, "auction gift confirm");
        assertEquals(4, count(buyer, Material.EMERALD), "items gone before confirming: nothing is created");

        fill(buyer);
        h.hold(seller, Material.APPLE, 3);
        h.run(seller, "auction gift Buyer");
        h.run(seller, "auction gift confirm");
        assertEquals(3, h.auctions().countPendingReturnItems(buyer.getUniqueId()));

        h.run(seller, "auction feature");
        list(Material.DIAMOND, 2, 100);
        double before = h.economy.balances.get(seller.getUniqueId());
        for (String sub : new String[] {"feature", "feature abc", "feature 9", "feature 1"}) {
            h.run(seller, "auction " + sub);
        }
        assertEquals(before - 500.0D, h.economy.balances.get(seller.getUniqueId()), 1e-9);
        h.run(seller, "auction feature 1");
        assertEquals(before - 500.0D, h.economy.balances.get(seller.getUniqueId()), 1e-9, "not charged twice");

        h.run(seller, "auction relist");
        market().expiredListings().onExpired(h.auctions().listActiveListings().get(0));
        h.auctions().listActiveListings()
                .forEach(listing -> h.run(seller, "auction cancel " + listing.id()));
        seller.getInventory().clear();
        for (String sub : new String[] {"relist", "relist abc", "relist 9", "relist 1"}) {
            h.run(seller, "auction " + sub);
        }
        assertTrue(h.auctions().listActiveListings().isEmpty(), "cannot relist items you no longer hold");
        seller.getInventory().addItem(new ItemStack(Material.DIAMOND, 2));
        h.run(seller, "auction relist 1");
        assertEquals(1, h.auctions().listActiveListings().size());
        assertEquals(0, count(seller, Material.DIAMOND));
    }

    @Test
    void placeholdersReflectTheMarket() {
        list(Material.DIAMOND, 2, 100);
        var expansion = new EzAuctionPlaceholderExpansion(h.auctions(), h.plugin.getDescription());
        List<String> keys = List.of("listings_count", "orders_count", "listing_limit", "listings_remaining",
                "returns_items", "global_listings", "global_orders", "unknown");
        for (String key : keys) {
            expansion.onRequest(seller, key);
            expansion.onRequest(null, key);
        }
        assertEquals("1", expansion.onRequest(seller, "listings_count"));
        assertEquals("", expansion.onRequest(seller, ""));
        assertEquals("ezauction", expansion.getIdentifier());
        assertFalse(expansion.getAuthor().isEmpty());
        assertFalse(expansion.getVersion().isEmpty());
        assertTrue(expansion.persist() && expansion.canRegister());

        expansion.setMarket(market());
        market().sellerStats().recordSale(seller.getUniqueId(), "Seller", 250.0D);
        for (String key : new String[] {"seller_sales", "seller_revenue", "seller_revenue_raw", "watchlist_count",
                "relist_available", "timed_active", "top_1_name", "top_1_sales", "top_1_revenue", "top_9_name",
                "top_x_name", "top_1_bogus", "average_diamond", "average_nothing"}) {
            expansion.onRequest(seller, key);
            expansion.onRequest(null, key);
        }
        assertEquals("1", expansion.onRequest(seller, "seller_sales"));
        assertEquals("Seller", expansion.onRequest(seller, "top_1_name"));
    }

    @Test
    void configuringDiscordFromInGame() throws Exception {
        for (String sub : new String[] {"", "test", "set channel 123", "test hello there", "disable", "enable",
                "reload", "role", "role show", "role set id 42", "role set name Trusted Traders", "role require true",
                "role show", "role clear", "role bogus", "webhook", "webhook set", "webhook set url http://evil",
                "webhook set url https://discord.com/api/webhooks/1/token", "webhook status", "webhook disable",
                "webhook test", "webhook enable", "webhook bogus", "bogus"}) {
            h.run(seller, ("auctiondiscord " + sub).trim());
        }

        // Replace the HTTP client so that nothing leaves the machine.
        var registryField = h.plugin.getRegistry().getClass().getDeclaredField("discordWebhookNotifier");
        registryField.setAccessible(true);
        DiscordWebhookNotifier notifier = (DiscordWebhookNotifier) registryField.get(h.plugin.getRegistry());
        HttpClient client = mock(HttpClient.class);
        @SuppressWarnings("unchecked")
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(204);
        when(client.send(any(), any())).thenAnswer(call -> response);
        when(client.sendAsync(any(), any())).thenAnswer(call -> CompletableFuture.completedFuture(response));
        var clientField = DiscordWebhookNotifier.class.getDeclaredField("httpClient");
        clientField.setAccessible(true);
        clientField.set(notifier, client);
        messages(seller);
        h.run(seller, "auctiondiscord webhook test");
        h.server.getScheduler().waitAsyncTasksFinished();
        assertTrue(messages(seller).stream().anyMatch(m -> m.contains("dispatched")));

        seller.setOp(false);
        h.run(seller, "auctiondiscord reload");
        h.server.dispatchCommand(h.server.getConsoleSender(), "auctiondiscord webhook status");
    }
}
