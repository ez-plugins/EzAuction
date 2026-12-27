package com.skyblockexp.ezauction.harness;

import static com.skyblockexp.ezauction.harness.PluginHarness.menuSize;
import static com.skyblockexp.ezauction.harness.PluginHarness.messages;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.skyblockexp.ezauction.config.AuctionBackendMessages;
import com.skyblockexp.ezauction.integration.DiscordIntegration;
import com.skyblockexp.ezauction.integration.DiscordWebhookNotifier;
import com.skyblockexp.ezauction.integration.EzCountdownIntegration;
import com.skyblockexp.ezauction.live.component.LiveAuctionComponentBuilder;
import com.skyblockexp.ezauction.model.AuctionListing;
import com.skyblockexp.ezauction.model.AuctionOrder;
import com.skyblockexp.ezauction.notification.AuctionNotificationService;
import com.skyblockexp.ezauction.storage.yaml.YamlAuctionStorage;
import com.skyblockexp.ezauction.transaction.AuctionTransactionService;
import com.skyblockexp.ezcountdown.api.EzCountdownApi;
import java.io.File;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.ServicePriority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Notifications, optional integrations, live menus and storage edge cases on a running plugin. */
class IntegrationPointsTest {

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

    private void list(ItemStack stack, int price) {
        seller.getInventory().setItemInMainHand(stack);
        h.run(seller, "auction sell " + price);
    }

    private static ItemStack named(Material material, String name) {
        ItemStack stack = new ItemStack(material);
        var meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(List.of("lore line"));
        stack.setItemMeta(meta);
        stack.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
        return stack;
    }

    private void chat(PlayerMock player, String message) {
        h.server.getPluginManager().callEvent(new AsyncPlayerChatEvent(false, player, message, Set.of()));
        h.tick();
    }

    @Test
    void everyEventReachesPlayersAndDiscord() {
        DiscordIntegration discord = mock(DiscordIntegration.class);
        when(discord.isEnabled()).thenReturn(true);
        when(discord.isEventEnabled(anyString())).thenReturn(true);
        DiscordWebhookNotifier webhook = mock(DiscordWebhookNotifier.class);
        when(webhook.isEnabled()).thenReturn(true);
        when(webhook.isEventEnabled(anyString())).thenReturn(true);
        h.plugin.getRegistry().discordIntegration = discord;
        h.plugin.getRegistry().discordWebhookNotifier = webhook;

        var transactions = new AuctionTransactionService(h.plugin, h.economy.vault, AuctionBackendMessages.defaults().economy(),
                AuctionBackendMessages.defaults().fallback());
        var notifications = new AuctionNotificationService(h.plugin, AuctionBackendMessages.defaults(), transactions);
        AuctionListing listing = new AuctionListing("id", seller.getUniqueId(), 10.0, System.currentTimeMillis() + 1000,
                new ItemStack(Material.DIAMOND, 2), 1.0, null);
        AuctionOrder order = new AuctionOrder("order", buyer.getUniqueId(), 10.0, System.currentTimeMillis() + 1000,
                new ItemStack(Material.EMERALD), 10.0);
        messages(seller);
        messages(buyer);

        notifications.notifySellerSale(listing);
        notifications.notifySellerExpiry(listing);
        notifications.notifySellerCancelled(listing);
        notifications.notifyAuctionStarted(listing, seller, Duration.ofMinutes(5));
        notifications.notifyAuctionStarted(listing, null, null);
        notifications.notifyAuctionBid(listing, buyer, 12.0);
        notifications.notifyOrderCreated(order, buyer);
        notifications.notifyOrderFulfilled(order, seller);
        notifications.notifyOrderCancelled(order);
        notifications.notifyOrderExpiry(order);

        assertFalse(messages(seller).isEmpty());
        assertFalse(messages(buyer).isEmpty());
        verify(discord, atLeastOnce()).sendMessageIfAllowed(any(), anyString());
        verify(webhook, atLeastOnce()).sendAuctionExpiry(anyString(), any(), anyString());
    }

    @Test
    void countdownsAreUsedOnlyWhenEzCountdownIsPresent() {
        var absent = new EzCountdownIntegration(h.plugin, true);
        assertFalse(absent.isAvailable());
        assertFalse(new EzCountdownIntegration(h.plugin, false, false).isAvailable());
        assertEquals(Optional.empty(), absent.startPlayerNotification(seller, 5, List.of(), "x", "y"));
        assertDoesNotThrow(() -> absent.stopNotification("handle"));

        EzCountdownApi api = mock(EzCountdownApi.class);
        when(api.sendNotification(any())).thenReturn(Optional.of("handle"));
        var countdown = MockBukkit.createMockPlugin("EzCountdown");
        h.server.getServicesManager().register(EzCountdownApi.class, api, countdown, ServicePriority.Normal);
        var present = new EzCountdownIntegration(h.plugin, false, true);
        assertTrue(present.isAvailable());
        assertEquals(Optional.of("handle"), present.startPlayerNotification(seller, 5,
                List.of("ACTION_BAR", "boss_bar", "nonsense"), "{formatted}", "done"));
        present.startPlayerNotification(seller, 5, null, " ", null);
        assertEquals(Optional.empty(), present.startPlayerNotification(seller, 0, List.of(), "x", "y"));
        present.stopNotification("handle");
        present.stopNotification(" ");
        verify(api).stopCountdown("handle");
    }

    @Test
    void liveMenusAndAnnouncementsDescribeVariedItems() {
        list(named(Material.DIAMOND_SWORD, "Excalibur"), 100);
        list(new ItemStack(Material.SHULKER_BOX), 200);
        list(new ItemStack(Material.DIAMOND, 64), 300);
        h.run(seller, "liveauction");
        h.run(buyer, "liveauction");
        h.server.getScheduler().performTicks(201L);
        h.run(seller, "liveauction");
        for (int slot = 0; slot < 54; slot++) {
            for (ClickType type : new ClickType[] {ClickType.LEFT, ClickType.RIGHT}) {
                if (menuSize(buyer) == 0) {
                    h.run(buyer, "liveauction");
                }
                if (slot < menuSize(buyer)) {
                    h.click(buyer, slot, type);
                }
            }
        }
        var state = h.live().getActiveAuctions().iterator().next();
        assertDoesNotThrow(() -> {
            LiveAuctionComponentBuilder.buildAnnouncementComponent(state, "$1", "$2", 2.0);
            LiveAuctionComponentBuilder.buildBidUpdateComponent(state, "$2", "$3", "Buyer", 3.0);
            LiveAuctionComponentBuilder.buildReminderComponent(state, "$2", 30L);
            LiveAuctionComponentBuilder.buildEndComponent(state, "$2", true, "Buyer");
            LiveAuctionComponentBuilder.buildEndComponent(state, "$2", false, null);
            LiveAuctionComponentBuilder.buildSellerLiveComponent(state);
            for (ItemStack stack : new ItemStack[] {null, new ItemStack(Material.AIR),
                    named(Material.BOW, "Longbow"), new ItemStack(Material.OAK_LOG, 3)}) {
                LiveAuctionComponentBuilder.buildItemHoverComponent(stack);
                LiveAuctionComponentBuilder.describeItem(stack);
            }
        });
    }

    @Test
    void typingPricesAndQuantitiesIntoTheOrderMenu() {
        h.hold(buyer, Material.EMERALD, 1);
        h.run(buyer, "order");
        int size = menuSize(buyer);
        assertTrue(size > 0, "holding an item opens the order builder");
        for (int slot = 0; slot < size; slot++) {
            for (String input : new String[] {"abc", "-1", "0", "5k", "cancel"}) {
                if (menuSize(buyer) == 0) {
                    h.hold(buyer, Material.EMERALD, 1);
                    h.run(buyer, "order");
                }
                h.click(buyer, slot, ClickType.LEFT);
                if (menuSize(buyer) != 0) {
                    break;
                }
                chat(buyer, input);
            }
        }
        assertTrue(h.auctions().listActiveOrders().size() <= 1);
    }

    @Test
    void confirmingAPurchaseThatIsNoLongerThere() {
        list(new ItemStack(Material.SHULKER_BOX), 100);
        h.run(buyer, "auction");
        h.click(buyer, 0, ClickType.RIGHT);
        for (int slot = 0; slot < 54; slot++) {
            if (menuSize(buyer) == 0) {
                h.run(buyer, "auction");
                h.click(buyer, 0, ClickType.RIGHT);
            }
            if (slot < menuSize(buyer)) {
                h.click(buyer, slot, ClickType.LEFT);
            }
        }
        list(new ItemStack(Material.DIAMOND), 100);
        buyer.closeInventory();
        h.run(buyer, "auction");
        h.click(buyer, 0, ClickType.LEFT);
        h.auctions().listActiveListings().forEach(listing -> h.run(seller, "auction cancel " + listing.id()));
        double before = h.economy.balances.get(buyer.getUniqueId());
        for (int slot = 0; slot < menuSize(buyer) && slot < 27; slot++) {
            h.click(buyer, slot, ClickType.LEFT);
        }
        assertEquals(before, h.economy.balances.get(buyer.getUniqueId()), 1e-9);
    }

    @Test
    void damagedYamlEntriesAreSkippedOnLoad() throws Exception {
        var plugin = MockBukkit.createMockPlugin("Storage");
        plugin.getDataFolder().mkdirs();
        String player = UUID.randomUUID().toString();
        var storage = new YamlAuctionStorage(plugin);
        assertTrue(storage.initialize());
        File[] files = plugin.getDataFolder().listFiles();
        assertTrue(files != null);
        Files.writeString(new File(plugin.getDataFolder(), "auctions.yml").toPath(), """
                listings:
                  scalar: 1
                  nobody: {price: 5}
                  badseller: {seller: nope, price: 5}
                  free: {seller: %1$s, price: 0}
                  noitem: {seller: %1$s, price: 5, expiry: 1}
                  baditem: {seller: %1$s, price: 5, expiry: 1, item: '!!!'}
                orders:
                  scalar: 1
                  badbuyer: {buyer: nope, price: 5}
                  free: {buyer: %1$s, price: 0}
                  noitem: {buyer: %1$s, price: 5}
                """.formatted(player));
        Files.writeString(new File(plugin.getDataFolder(), "auction-returns.yml").toPath(), """
                returns:
                  nope: []
                  %s: ['!!!', 3]
                """.formatted(player));
        var snapshot = assertDoesNotThrow(storage::load);
        assertTrue(snapshot.listings().isEmpty());
        assertTrue(snapshot.orders().isEmpty());
        storage.close();
    }
}
