package com.skyblockexp.ezauction.persistence;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.skyblockexp.ezauction.model.AuctionListing;
import com.skyblockexp.ezauction.storage.AuctionStorage;
import com.skyblockexp.ezauction.storage.AuctionStorageSnapshot;
import com.skyblockexp.ezauction.storage.DistributedAuctionListingStorage;
import com.skyblockexp.ezauction.storage.StorageException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.ArgumentCaptor;

class AuctionPersistenceCheckpointTest {

    private interface Storage extends AuctionStorage, DistributedAuctionListingStorage {
    }

    private final Storage storage = mock(Storage.class);
    private AuctionPersistenceManager manager;

    @BeforeEach
    void setUp() {
        MockBukkit.getOrCreateMock();
        manager = new AuctionPersistenceManager(storage, storage, Executors.newSingleThreadExecutor());
        manager.setStorageReady(true);
        when(storage.load()).thenReturn(AuctionStorageSnapshot.empty());
    }

    @AfterEach
    void tearDown() {
        manager.shutdown();
        MockBukkit.unmock();
    }

    private static AuctionListing listing(String id) {
        return new AuctionListing(id, UUID.randomUUID(), 1.0, Long.MAX_VALUE, new ItemStack(Material.DIAMOND), 0.0, null);
    }

    private void checkpoint(List<AuctionListing> listings) {
        manager.checkpoint(listings, List.of(), Map.of());
    }

    @Test
    void failsWhenSavingFails() {
        doThrow(new StorageException("down")).when(storage).saveReturns(any());
        assertThrows(StorageException.class, () -> checkpoint(List.of()));
    }

    @Test
    void failsWhenReadingFails() {
        when(storage.load()).thenThrow(new StorageException("down"));
        assertThrows(StorageException.class, () -> checkpoint(List.of()));
    }

    @Test
    void failsWhenAListingIsMissingWhenReadBack() {
        assertThrows(StorageException.class, () -> checkpoint(List.of(listing("a"))));
    }

    @Test
    void retriesADeleteThatFailedEarlier() {
        doThrow(new StorageException("down")).when(storage).deleteListing("sold");
        manager.deleteListing("sold");
        manager.awaitPersistenceCompletion();
        assertThrows(StorageException.class, () -> checkpoint(List.of()), "still failing");

        doNothing().when(storage).deleteListing("sold");
        assertDoesNotThrow(() -> checkpoint(List.of()));
        verify(storage, times(3)).deleteListing("sold");
    }

    @Test
    @SuppressWarnings("unchecked")
    void writesACopyOfThePendingReturns() {
        UUID player = UUID.randomUUID();
        List<ItemStack> items = new ArrayList<>(List.of(new ItemStack(Material.APPLE, 2)));
        Map<UUID, List<ItemStack>> live = new java.util.HashMap<>(Map.of(player, items));

        manager.saveReturns(live);
        items.get(0).setAmount(1);
        items.clear();
        manager.awaitPersistenceCompletion();

        ArgumentCaptor<Map<UUID, List<ItemStack>>> saved = ArgumentCaptor.forClass(Map.class);
        verify(storage).saveReturns(saved.capture());
        assertEquals(2, saved.getValue().get(player).get(0).getAmount());
    }
}
