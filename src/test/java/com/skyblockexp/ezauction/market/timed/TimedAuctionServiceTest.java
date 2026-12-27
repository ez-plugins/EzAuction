package com.skyblockexp.ezauction.market.timed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.skyblockexp.ezauction.claim.AuctionClaimService;
import com.skyblockexp.ezauction.market.MarketConfiguration;
import com.skyblockexp.ezauction.market.MarketHooks;
import com.skyblockexp.ezauction.market.MarketMessages;
import com.skyblockexp.ezauction.model.AuctionOperationResult;
import com.skyblockexp.ezauction.transaction.AuctionTransactionService;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class TimedAuctionServiceTest {

    private ServerMock server;
    private AuctionTransactionService transactions;
    private AuctionClaimService claims;
    private Map<UUID, List<ItemStack>> returns;
    private TimedAuctionService service;
    private PlayerMock seller;
    private PlayerMock bidder;
    private PlayerMock rival;

    @BeforeEach
    void setUp() {
        server = MockBukkit.getOrCreateMock();
        JavaPlugin plugin = MockBukkit.createMockPlugin();
        transactions = mock(AuctionTransactionService.class);
        when(transactions.withdrawBuyer(org.mockito.ArgumentMatchers.any(), anyDouble()))
                .thenReturn(AuctionOperationResult.success(""));
        when(transactions.creditSeller(org.mockito.ArgumentMatchers.any(), anyDouble()))
                .thenReturn(AuctionOperationResult.success(""));
        when(transactions.quoteSalesTax(org.mockito.ArgumentMatchers.any(), anyDouble(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(AuctionTransactionService.TaxQuote.NONE);
        when(transactions.formatCurrency(anyDouble())).thenAnswer(inv -> "$" + inv.getArgument(0));
        claims = mock(AuctionClaimService.class);
        returns = new HashMap<>();
        MarketConfiguration.TimedAuctions settings = MarketConfiguration.defaults().timedAuctions();
        service = new TimedAuctionService(plugin, settings, new MarketMessages(new YamlConfiguration(), null),
                transactions, claims, returns, () -> { }, null, null, MarketHooks.NONE);
        seller = server.addPlayer("seller");
        bidder = server.addPlayer("bidder");
        rival = server.addPlayer("rival");
    }

    @AfterEach
    void tearDown() {
        try {
            MockBukkit.unmock();
        } catch (Throwable ignored) {
        }
    }

    private String createAuction(double start) {
        seller.getInventory().setItemInMainHand(new ItemStack(Material.DIAMOND, 4));
        AuctionOperationResult result = service.create(seller, seller.getInventory().getItemInMainHand(), start,
                Duration.ofHours(1));
        assertTrue(result.success(), result.message());
        assertEquals(0, seller.getInventory().all(Material.DIAMOND).size(), "item is taken from the seller");
        return service.active().get(0).id();
    }

    @Test
    void createRejectsBadInput() {
        assertFalse(service.create(seller, new ItemStack(Material.AIR), 10, Duration.ofHours(1)).success());
        seller.getInventory().setItemInMainHand(new ItemStack(Material.DIAMOND));
        assertFalse(service.create(seller, seller.getInventory().getItemInMainHand(), -1, Duration.ofHours(1)).success());
        assertFalse(service.create(seller, seller.getInventory().getItemInMainHand(), 10, Duration.ofSeconds(30)).success(),
                "shorter than the minimum duration");
        assertTrue(service.active().isEmpty());
    }

    @Test
    void bidMustMeetStartingBidThenIncrement() {
        String id = createAuction(100);
        assertFalse(service.bid(bidder, id, 99).success());
        assertTrue(service.bid(bidder, id, 100).success());
        // 5% of 100 = 5 (larger than the flat 1.0)
        assertEquals(105.0, service.minimumNextBid(service.find(id)), 1e-9);
        assertFalse(service.bid(rival, id, 104).success());
        assertTrue(service.bid(rival, id, 105).success());
        assertEquals("rival", service.find(id).highestBidderName());
        assertEquals(2, service.find(id).bidCount());
    }

    @Test
    void outbidRefundsThePreviousBidderAndSellerCannotBid() {
        String id = createAuction(50);
        assertTrue(service.bid(bidder, id, 50).success());
        assertTrue(service.bid(rival, id, 60).success());
        verify(transactions).refundOrderBuyer(bidder.getUniqueId(), 50.0);
        assertFalse(service.bid(seller, id, 500).success());
        verify(transactions, never()).withdrawBuyer(eq(seller), anyDouble());
    }

    @Test
    void failedPaymentLeavesAuctionUntouched() {
        String id = createAuction(50);
        when(transactions.withdrawBuyer(eq(bidder), anyDouble()))
                .thenReturn(AuctionOperationResult.failure("no money"));
        assertFalse(service.bid(bidder, id, 50).success());
        assertFalse(service.find(id).hasBids());
    }

    @Test
    void lateBidExtendsTheAuction() {
        // Ends in 25 seconds: inside the default 30s anti-snipe window, with slack for slow machines.
        TimedAuction shortFuse = new TimedAuction("short", seller.getUniqueId(), "seller",
                new ItemStack(Material.GOLD_INGOT), 10, System.currentTimeMillis() + 25_000L);
        injectAuction(shortFuse);
        long end = shortFuse.endMillis();
        assertTrue(service.bid(bidder, "short", 10).success());
        assertTrue(shortFuse.endMillis() > end, "bid inside the anti-snipe window pushes the end back");
    }

    @Test
    void settlementPaysSellerAndDeliversItemToWinner() {
        String id = createAuction(100);
        service.bid(bidder, id, 100);
        service.bid(rival, id, 120);
        TimedAuction auction = service.find(id);
        forceEnd(auction);
        service.tick();
        assertNull(service.find(id), "settled auctions are removed");
        verify(transactions).creditSeller(seller.getUniqueId(), 120.0);
        assertEquals(4, rival.getInventory().all(Material.DIAMOND).values().stream().mapToInt(ItemStack::getAmount).sum());
        assertEquals(0, bidder.getInventory().all(Material.DIAMOND).size());
    }

    @Test
    void settlementWithoutBidsReturnsItemToSeller() {
        String id = createAuction(100);
        TimedAuction auction = service.find(id);
        forceEnd(auction);
        service.tick();
        assertEquals(4, seller.getInventory().all(Material.DIAMOND).values().stream().mapToInt(ItemStack::getAmount).sum());
        verify(transactions, never()).creditSeller(org.mockito.ArgumentMatchers.any(), anyDouble());
    }

    @Test
    void cancelOnlyWithoutBids() {
        String id = createAuction(100);
        assertFalse(service.cancel(bidder.getUniqueId(), id, false).success(), "not the owner");
        service.bid(bidder, id, 100);
        assertFalse(service.cancel(seller.getUniqueId(), id, false).success(), "has bids");
        assertNotNull(service.find(id));
        assertTrue(service.cancel(seller.getUniqueId(), id, true).success(), "admin override refunds the bidder");
        verify(transactions).refundOrderBuyer(bidder.getUniqueId(), 100.0);
    }

    @Test
    void sellerLimitIsEnforced() {
        MarketConfiguration.TimedAuctions s = MarketConfiguration.defaults().timedAuctions();
        for (int i = 0; i < s.maxPerPlayer(); i++) {
            seller.getInventory().setItemInMainHand(new ItemStack(Material.STONE));
            assertTrue(service.create(seller, seller.getInventory().getItemInMainHand(), 5, Duration.ofHours(1)).success());
        }
        seller.getInventory().setItemInMainHand(new ItemStack(Material.STONE));
        assertFalse(service.create(seller, seller.getInventory().getItemInMainHand(), 5, Duration.ofHours(1)).success());
    }

    // ---- helpers: reach into the auction via reflection so tests do not wait for real time

    private void forceEnd(TimedAuction auction) {
        try {
            var field = TimedAuction.class.getDeclaredField("endMillis");
            field.setAccessible(true);
            field.setLong(auction, System.currentTimeMillis() - 1);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    private void injectAuction(TimedAuction auction) {
        try {
            var field = TimedAuctionService.class.getDeclaredField("auctions");
            field.setAccessible(true);
            ((Map<String, TimedAuction>) field.get(service)).put(auction.id(), auction);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
