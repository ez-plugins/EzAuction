package com.skyblockexp.ezauction.storage.mysql;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.skyblockexp.ezauction.config.AuctionStorageConfiguration;
import com.skyblockexp.ezauction.live.preferences.MysqlPlayerLivePreferencesStorage;
import com.skyblockexp.ezauction.live.preferences.PlayerLivePreferences;
import com.skyblockexp.ezauction.model.AuctionListing;
import com.skyblockexp.ezauction.model.AuctionOrder;
import com.skyblockexp.ezauction.storage.StorageException;
import com.skyblockexp.ezauction.transaction.AuctionTransactionHistoryEntry;
import com.skyblockexp.ezauction.transaction.AuctionTransactionType;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockbukkit.mockbukkit.MockBukkit;

class MysqlStorageTest {

    private static final Logger LOGGER = Logger.getLogger("test");

    private FakeJdbc jdbc;
    private AuctionStorageConfiguration.Mysql mysql;

    @BeforeEach
    void setUp() {
        MockBukkit.getOrCreateMock();
        YamlConfiguration config = new YamlConfiguration();
        config.set("type", "mysql");
        config.set("mysql.host", "db.invalid");
        config.set("mysql.database", "auctions");
        config.set("mysql.username", "user");
        config.set("mysql.password", "secret");
        config.set("mysql.table-prefix", "ez_");
        mysql = AuctionStorageConfiguration.from(config).mysql();
        jdbc = new FakeJdbc();
    }

    @AfterEach
    void tearDown() {
        jdbc.close();
        MockBukkit.unmock();
    }

    private static AuctionListing listing(String id, UUID team) {
        return new AuctionListing(id, UUID.randomUUID(), 12.5, System.currentTimeMillis() + 60_000L,
                new ItemStack(Material.DIAMOND, 3), 1.0, team);
    }

    @Test
    void listingsOrdersAndReturnsRoundTrip() {
        var storage = new MysqlAuctionListingStorage(MockBukkit.createMockPlugin(), mysql);
        assertTrue(storage.load().listings().isEmpty(), "not initialised yet");
        assertTrue(storage.initialize());
        assertTrue(storage.initialize(), "idempotent");

        AuctionListing open = listing("open", null);
        AuctionListing team = listing("team", UUID.randomUUID());
        AuctionOrder order = new AuctionOrder("order", UUID.randomUUID(), 5.0, System.currentTimeMillis() + 60_000L,
                new ItemStack(Material.EMERALD, 2), 10.0);
        UUID player = UUID.randomUUID();
        storage.insertListing(open);
        storage.insertListing(team);
        storage.saveListings(List.of(open, team), List.of(order));
        storage.saveReturns(Map.of(player, List.of(new ItemStack(Material.APPLE, 2))));

        var snapshot = storage.load();
        assertEquals(2, snapshot.listings().size());
        assertEquals(team.teamId(), snapshot.listings().get("team").teamId());
        assertEquals(12.5, snapshot.listings().get("open").price(), 1e-9);
        assertEquals(10.0, snapshot.orders().get("order").reservedAmount(), 1e-9);
        assertEquals(2, snapshot.pendingReturns().get(player).get(0).getAmount());

        storage.insertListing(listing("late", null));
        assertTrue(storage.tryClaimListing("late"));
        assertFalse(storage.tryClaimListing("late"), "only one server can claim a listing");
        storage.deleteListing("open");
        assertEquals(1, storage.load().listings().size());
        storage.close();
    }

    @Test
    void historyRoundTripsPerPlayerAndInBulk() {
        var storage = new MysqlAuctionHistoryStorage(LOGGER, mysql);
        assertTrue(storage.initialize());
        UUID player = UUID.randomUUID();
        Deque<AuctionTransactionHistoryEntry> entries = new ArrayDeque<>();
        entries.add(new AuctionTransactionHistoryEntry("a", AuctionTransactionType.BUY, UUID.randomUUID(), "Bob",
                5.0, 100L, new ItemStack(Material.DIAMOND)));
        entries.add(new AuctionTransactionHistoryEntry("b", AuctionTransactionType.SELL, null, null, 7.0, 200L, null));

        storage.savePlayerHistory(player, entries);
        var loaded = storage.loadAll().get(player);
        assertEquals(2, loaded.size());
        assertEquals("a", loaded.peekFirst().transactionId());

        storage.saveAll(Map.of(player, entries));
        assertEquals(2, storage.loadAll().get(player).size(), "bulk save replaces, not appends");
        storage.close();
    }

    @Test
    void livePreferencesRoundTrip() {
        var storage = new MysqlPlayerLivePreferencesStorage(LOGGER, mysql);
        storage.initialize();
        UUID player = UUID.randomUUID();
        assertEquals(null, storage.load(player), "nothing stored yet");
        PlayerLivePreferences preferences = PlayerLivePreferences.defaults(player);
        storage.save(preferences);
        storage.save(preferences);
        assertEquals(player, storage.load(player).playerId());
        assertEquals(1, storage.loadAll().size());
    }

    @Test
    void anUnreachableDatabaseNeverLooksLikeSuccess() {
        var listings = new MysqlAuctionListingStorage(MockBukkit.createMockPlugin(), mysql);
        var history = new MysqlAuctionHistoryStorage(LOGGER, mysql);
        var preferences = new MysqlPlayerLivePreferencesStorage(LOGGER, mysql);
        jdbc.down = true;
        assertFalse(listings.initialize());
        assertFalse(history.initialize());
        assertDoesNotThrow(() -> preferences.initialize());
        jdbc.down = false;
        assertTrue(listings.initialize());
        assertTrue(history.initialize());
        jdbc.down = true;
        UUID player = UUID.randomUUID();
        List<Executable> mustFail = List.of(
                listings::load,
                () -> listings.saveListings(List.of(), List.of()),
                () -> listings.insertListing(listing("y", null)),
                () -> listings.deleteListing("x"),
                () -> listings.saveReturns(Map.of(player, List.of(new ItemStack(Material.APPLE)))),
                history::loadAll,
                () -> history.saveAll(Map.of()),
                () -> history.savePlayerHistory(player, new ArrayDeque<>()));
        for (Executable call : mustFail) {
            assertThrows(StorageException.class, call);
        }
        assertFalse(listings.tryClaimListing("x"));
        assertDoesNotThrow(() -> {
            preferences.load(player);
            preferences.save(PlayerLivePreferences.defaults(player));
            preferences.loadAll();
        });
    }
}
