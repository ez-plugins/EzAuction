package com.skyblockexp.ezauction.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class WatchlistAndEarningsTest {

    private ServerMock server;
    private final MarketMessages messages = new MarketMessages(new YamlConfiguration(), null);

    @BeforeEach
    void setUp() {
        server = MockBukkit.getOrCreateMock();
    }

    @AfterEach
    void tearDown() {
        try {
            MockBukkit.unmock();
        } catch (Throwable ignored) {
        }
    }

    private WatchlistService watchlist(int max) {
        return new WatchlistService(new MarketConfiguration.Watchlist(true, max, true, true, 2), messages, null,
                amount -> "$" + amount);
    }

    private EarningsLedger ledger(int detailLines) {
        return new EarningsLedger(new MarketConfiguration.OfflineEarnings(true, detailLines), messages, null,
                amount -> "$" + amount);
    }

    @Test
    void watchlistEnforcesLimitAndToggles() {
        WatchlistService watchlist = watchlist(2);
        UUID id = UUID.randomUUID();
        assertEquals(WatchlistService.AddResult.ADDED, watchlist.add(id, Material.DIAMOND));
        assertEquals(WatchlistService.AddResult.ALREADY_WATCHING, watchlist.add(id, Material.DIAMOND));
        assertEquals(WatchlistService.AddResult.ADDED, watchlist.add(id, Material.EMERALD));
        assertEquals(WatchlistService.AddResult.LIMIT_REACHED, watchlist.add(id, Material.GOLD_INGOT));
        assertTrue(watchlist.remove(id, Material.EMERALD));
        assertFalse(watchlist.remove(id, Material.EMERALD));
        assertFalse(watchlist.toggle(id, Material.DIAMOND), "toggle removes a watched item");
        assertTrue(watchlist.toggle(id, Material.DIAMOND), "toggle adds it back");
    }

    @Test
    void onlineWatcherIsNotifiedImmediatelyButNotTheSeller() {
        WatchlistService watchlist = watchlist(5);
        PlayerMock watcher = server.addPlayer("watcher");
        PlayerMock seller = server.addPlayer("seller");
        watchlist.add(watcher.getUniqueId(), Material.DIAMOND);
        watchlist.add(seller.getUniqueId(), Material.DIAMOND);

        watchlist.onListed(new ItemStack(Material.DIAMOND, 3), seller.getUniqueId(), "seller", 50);

        String received = watcher.nextMessage();
        assertNotNull(received);
        assertTrue(received.contains("notify-listed"), received);
        assertNull(seller.nextMessage(), "the seller is never notified about their own listing");
    }

    @Test
    void offlineWatcherGetsQueuedEventsOnLoginCappedAndCleared() {
        WatchlistService watchlist = watchlist(5);
        PlayerMock watcher = server.addPlayer("watcher");
        UUID watcherId = watcher.getUniqueId();
        watchlist.add(watcherId, Material.EMERALD);
        watcher.disconnect();
        UUID seller = UUID.randomUUID();
        for (int i = 0; i < 4; i++) {
            watchlist.onListed(new ItemStack(Material.EMERALD), seller, "seller", 10 + i);
        }
        // Simulate the same player coming back by delivering through a mock that shares the stored id.
        PlayerMock returning = org.mockito.Mockito.spy(server.addPlayer("watcher2"));
        org.mockito.Mockito.when(returning.getUniqueId()).thenReturn(watcherId);
        watchlist.deliverPending(returning);
        assertTrue(returning.nextMessage().contains("login-header"));
        int events = 0;
        while (returning.nextMessage() != null) {
            events++;
        }
        assertEquals(2, events, "only the newest max-pending-notifications (2) events are kept");
        watchlist.deliverPending(returning);
        assertNull(returning.nextMessage(), "queue is cleared after delivery");
    }

    @Test
    void earningsAreOnlyRecordedWhileOfflineAndShownOnce() {
        EarningsLedger ledger = ledger(2);
        UUID offlineSeller = UUID.randomUUID();
        ledger.recordIfOffline(offlineSeller, "1x Diamond", 10.0);
        ledger.recordIfOffline(offlineSeller, "2x Gold", 5.5);
        ledger.recordIfOffline(offlineSeller, "3x Iron", 1.0);
        EarningsLedger.Summary summary = ledger.peek(offlineSeller);
        assertEquals(3, summary.sales());
        assertEquals(16.5, summary.total(), 1e-9);

        PlayerMock online = server.addPlayer("online");
        ledger.recordIfOffline(online.getUniqueId(), "1x Dirt", 99.0);
        assertNull(ledger.peek(online.getUniqueId()), "online sellers already got the instant message");

        PlayerMock returning = org.mockito.Mockito.spy(server.addPlayer("returning"));
        org.mockito.Mockito.when(returning.getUniqueId()).thenReturn(offlineSeller);
        ledger.deliver(returning);
        String first = returning.nextMessage();
        assertTrue(first.contains("earnings.summary"), first);
        assertTrue(returning.nextMessage().contains("earnings.line"));
        assertTrue(returning.nextMessage().contains("earnings.line"));
        assertTrue(returning.nextMessage().contains("earnings.more"), "1 of 3 sales is not listed in detail");
        assertNull(ledger.peek(offlineSeller), "summary is cleared once delivered");
    }
}
