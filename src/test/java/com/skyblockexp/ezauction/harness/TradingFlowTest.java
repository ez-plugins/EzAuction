package com.skyblockexp.ezauction.harness;

import static com.skyblockexp.ezauction.harness.PluginHarness.count;
import static com.skyblockexp.ezauction.harness.PluginHarness.messages;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.skyblockexp.ezauction.model.AuctionListing;
import com.skyblockexp.ezauction.model.AuctionOperationResult;
import com.skyblockexp.ezauction.model.AuctionOrder;
import com.skyblockexp.ezauction.transaction.AuctionTransactionHistory;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Money and items moving between two players, plus regressions found while testing on a real server. */
class TradingFlowTest {

    private static final double START = 100_000.0D;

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

    private AuctionListing list(Material material, int amount, double price) {
        h.hold(seller, material, amount);
        h.run(seller, "auction sell " + price);
        return h.auctions().listActiveListings().stream()
                .filter(l -> l.item().getType() == material).findFirst().orElseThrow();
    }

    private AuctionOrder order(Material material, int amount, double price) {
        h.hold(buyer, material, 1);
        h.run(buyer, "auction order " + price + " " + amount);
        return h.auctions().listActiveOrders().get(0);
    }

    private int historySize(PlayerMock player) {
        return h.service("transactionHistory", AuctionTransactionHistory.class)
                .getHistory(player.getUniqueId()).size();
    }

    /** Lets the announcement queue promote the next live auction. */
    private String startLiveAuction() {
        h.server.getScheduler().performTicks(201L);
        return h.live().getActiveAuctions().iterator().next().id();
    }

    private void finishLiveAuctions() {
        h.server.getScheduler().performTicks(20L * 180);
    }

    @Test
    void purchaseMovesMoneyAndItemAndRefundsTheDeposit() {
        AuctionListing listing = list(Material.DIAMOND, 8, 200);
        assertEquals(START - 10, h.economy.balance(seller.getUniqueId()), 1e-9, "5% deposit");

        assertTrue(h.auctions().purchaseListing(buyer, listing.id()).success());

        assertEquals(8, count(buyer, Material.DIAMOND));
        assertEquals(START - 200, h.economy.balance(buyer.getUniqueId()), 1e-9);
        assertEquals(START + 200, h.economy.balance(seller.getUniqueId()), 1e-9);
        assertTrue(h.auctions().listActiveListings().isEmpty());
        assertEquals(1, historySize(buyer));
        assertEquals(1, historySize(seller));
    }

    @Test
    void partialPurchaseLeavesTheRestOnSale() {
        AuctionListing listing = list(Material.DIAMOND, 10, 100);
        assertTrue(h.auctions().purchaseListing(buyer, listing.id(), 4).success());
        assertEquals(4, count(buyer, Material.DIAMOND));
        AuctionListing rest = h.auctions().listActiveListings().get(0);
        assertEquals(6, rest.item().getAmount());
        assertEquals(60.0, rest.price(), 1e-9);
    }

    @Test
    void refusedPurchasesChangeNothing() {
        AuctionListing listing = list(Material.DIAMOND, 8, 200);
        assertFalse(h.auctions().purchaseListing(seller, listing.id()).success(), "own listing");
        assertFalse(h.auctions().purchaseListing(buyer, "missing").success());
        h.economy.balances.put(buyer.getUniqueId(), 1.0D);
        assertFalse(h.auctions().purchaseListing(buyer, listing.id()).success(), "cannot afford");
        h.economy.balances.put(buyer.getUniqueId(), START);
        h.economy.rejectDeposits = true;
        assertFalse(h.auctions().purchaseListing(buyer, listing.id()).success(), "seller cannot be paid");
        assertEquals(0, count(buyer, Material.DIAMOND));
        h.economy.rejectDeposits = false;
        for (int slot = 0; slot < 36; slot++) {
            buyer.getInventory().setItem(slot, new ItemStack(Material.STONE, 64));
        }
        assertFalse(h.auctions().purchaseListing(buyer, listing.id()).success(), "no room");
        assertEquals(1, h.auctions().listActiveListings().size());
    }

    @Test
    void creatingAListingOrOrderRecordsNoTradeHistory() {
        list(Material.DIAMOND, 8, 200);
        messages(buyer);
        order(Material.EMERALD, 2, 10);
        assertEquals(0, historySize(seller));
        assertEquals(0, historySize(buyer));
        assertFalse(messages(buyer).stream().anyMatch(m -> m.contains("fulfilled")),
                "a new order must not announce itself as fulfilled");
    }

    @Test
    void cancellingAListingAlsoWithdrawsItsLiveAuction() {
        AuctionListing listing = list(Material.DIAMOND, 64, 100);
        String auction = startLiveAuction();
        assertTrue(h.live().bid(buyer, auction, 100).success());

        assertTrue(h.auctions().cancelListing(seller.getUniqueId(), listing.id()).success());
        finishLiveAuctions();

        assertTrue(h.live().getActiveAuctions().isEmpty());
        assertEquals(64, count(seller, Material.DIAMOND), "returned exactly once");
        assertEquals(0, count(buyer, Material.DIAMOND));
        assertEquals(START, h.economy.balance(buyer.getUniqueId()), 1e-9, "bid refunded");
    }

    @Test
    void buyingAListingAlsoWithdrawsItsLiveAuction() {
        AuctionListing listing = list(Material.DIAMOND, 8, 100);
        startLiveAuction();
        assertTrue(h.auctions().purchaseListing(buyer, listing.id()).success());
        finishLiveAuctions();
        assertEquals(8, count(buyer, Material.DIAMOND));
        assertEquals(0, count(seller, Material.DIAMOND));
    }

    @Test
    void unsoldLiveAuctionKeepsTheListingOnSale() {
        list(Material.DIAMOND, 8, 100);
        startLiveAuction();
        finishLiveAuctions();
        assertEquals(1, h.auctions().listActiveListings().size());
        assertEquals(0, count(seller, Material.DIAMOND));
    }

    @Test
    void soldLiveAuctionRemovesTheListingAndRefundsTheDeposit() {
        list(Material.DIAMOND, 8, 100);
        String auction = startLiveAuction();
        assertTrue(h.live().bid(buyer, auction, 150).success());
        finishLiveAuctions();
        assertTrue(h.auctions().listActiveListings().isEmpty());
        assertEquals(8, count(buyer, Material.DIAMOND));
        assertEquals(START + 150, h.economy.balance(seller.getUniqueId()), 1e-9);
    }

    @Test
    void forceCancellingALiveAuctionDoesNotDuplicateTheListedItem() {
        list(Material.DIAMOND, 8, 100);
        String auction = startLiveAuction();
        h.live().bid(buyer, auction, 150);
        assertTrue(h.live().forceCancel(auction).success());
        assertEquals(0, count(seller, Material.DIAMOND), "the listing still holds the item");
        assertEquals(1, h.auctions().listActiveListings().size());
        assertEquals(START, h.economy.balance(buyer.getUniqueId()), 1e-9);
        assertFalse(h.live().forceCancel(auction).success());
    }

    @Test
    void stoppingThePluginRefundsLiveBidsAndKeepsListings() {
        list(Material.DIAMOND, 8, 100);
        String auction = startLiveAuction();
        h.live().bid(buyer, auction, 150);
        h.server.getPluginManager().disablePlugin(h.plugin);
        assertEquals(START, h.economy.balance(buyer.getUniqueId()), 1e-9);
        java.io.File data = new java.io.File(h.plugin.getDataFolder(), "auction-listings.yml");
        assertTrue(data.exists() && data.length() > 0, "listings are flushed on shutdown");
    }

    @Test
    void sellerCanDeliverAnOrderAndBothSidesGetHistory() {
        AuctionOrder order = order(Material.EMERALD, 5, 10);
        h.hold(seller, Material.EMERALD, 16);
        assertFalse(h.auctions().fulfillOrder(buyer, order.id()).success(), "own order");
        assertTrue(h.auctions().fulfillOrder(seller, order.id()).success());
        assertEquals(11, count(seller, Material.EMERALD));
        assertEquals(6, count(buyer, Material.EMERALD), "1 held template plus 5 delivered");
        assertTrue(h.auctions().listActiveOrders().isEmpty());
        assertEquals(1, historySize(seller));
        assertEquals(1, historySize(buyer));
    }

    @Test
    void cancellingAnOrderRefundsItWithoutHistoryOrStorageWarnings() {
        AuctionOrder order = order(Material.EMERALD, 5, 10);
        messages(buyer);
        assertFalse(h.auctions().cancelOrder(seller.getUniqueId(), order.id()).success());
        assertTrue(h.auctions().cancelOrder(buyer.getUniqueId(), order.id()).success());
        assertEquals(START, h.economy.balance(buyer.getUniqueId()), 1e-9);
        assertEquals(0, historySize(buyer));
        assertFalse(messages(buyer).stream().anyMatch(m -> m.contains("inventory was full")));
    }

    @Test
    void cancellingWithAFullInventoryStoresTheItemForClaiming() {
        AuctionListing listing = list(Material.DIAMOND, 8, 100);
        for (int slot = 0; slot < seller.getInventory().getSize(); slot++) {
            seller.getInventory().setItem(slot, new ItemStack(Material.STONE, 64));
        }
        assertTrue(h.auctions().cancelListing(seller.getUniqueId(), listing.id()).success());
        h.tick();
        assertEquals(8, h.auctions().countPendingReturnItems(seller.getUniqueId()));
        assertFalse(h.auctions().claimReturnItems(seller).success(), "still full");
        seller.getInventory().clear();
        assertTrue(h.auctions().claimReturnItems(seller).success());
        assertEquals(8, count(seller, Material.DIAMOND));
        assertFalse(h.auctions().claimReturnItems(seller).success(), "nothing left");
    }

    @Test
    void listingsAndOrdersSurviveARestart() {
        list(Material.DIAMOND, 8, 100);
        order(Material.EMERALD, 5, 10);
        h.server.getPluginManager().disablePlugin(h.plugin);
        h.server.getPluginManager().enablePlugin(h.plugin);
        assertEquals(1, h.auctions().listActiveListings().size());
        assertEquals(1, h.auctions().listActiveOrders().size());
    }

    @Test
    void offlineSellerIsStillPaid() {
        AuctionListing listing = list(Material.DIAMOND, 8, 200);
        UUID sellerId = seller.getUniqueId();
        seller.disconnect();
        AuctionOperationResult result = h.auctions().purchaseListing(buyer, listing.id());
        assertTrue(result.success(), result.message());
        assertEquals(START + 200, h.economy.balance(sellerId), 1e-9);
    }
}
