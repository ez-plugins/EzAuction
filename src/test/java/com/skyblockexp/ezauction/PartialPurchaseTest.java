package com.skyblockexp.ezauction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.skyblockexp.ezauction.claim.AuctionClaimService;
import com.skyblockexp.ezauction.config.AuctionBackendMessages;
import com.skyblockexp.ezauction.config.AuctionConfiguration;
import com.skyblockexp.ezauction.config.AuctionListingRules;
import com.skyblockexp.ezauction.history.AuctionTransactionHistoryService;
import com.skyblockexp.ezauction.market.MarketHooks;
import com.skyblockexp.ezauction.model.AuctionListing;
import com.skyblockexp.ezauction.model.AuctionOperationResult;
import com.skyblockexp.ezauction.model.AuctionOrder;
import com.skyblockexp.ezauction.notification.AuctionNotificationService;
import com.skyblockexp.ezauction.persistence.AuctionPersistenceManager;
import com.skyblockexp.ezauction.service.AuctionListingService;
import com.skyblockexp.ezauction.transaction.AuctionTransactionService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class PartialPurchaseTest {

    private ServerMock server;
    private AuctionTransactionService transactions;
    private AuctionListingService service;
    private Map<String, AuctionListing> listings;
    private PlayerMock buyer;
    private UUID sellerId;

    @BeforeEach
    void setUp() {
        server = MockBukkit.getOrCreateMock();
        transactions = mock(AuctionTransactionService.class);
        when(transactions.withdrawBuyer(any(), anyDouble())).thenReturn(AuctionOperationResult.success(""));
        when(transactions.creditSeller(any(), anyDouble())).thenReturn(AuctionOperationResult.success(""));
        when(transactions.quoteSalesTax(any(), anyDouble(), any())).thenReturn(AuctionTransactionService.TaxQuote.NONE);
        listings = new HashMap<>();
        Map<UUID, List<ItemStack>> pendingReturns = new HashMap<>();
        AuctionClaimService claims = new AuctionClaimService(pendingReturns, AuctionBackendMessages.defaults());
        service = new AuctionListingService(transactions, mock(com.skyblockexp.ezauction.api.AuctionListingLimitResolver.class),
                mock(AuctionConfiguration.class), AuctionListingRules.defaults(), null,
                mock(AuctionPersistenceManager.class), mock(AuctionNotificationService.class), claims,
                mock(AuctionTransactionHistoryService.class), pendingReturns, listings, new HashMap<String, AuctionOrder>());
        buyer = server.addPlayer("buyer");
        sellerId = UUID.randomUUID();
        listings.put("l1", new AuctionListing("l1", sellerId, 64.0, System.currentTimeMillis() + 3_600_000L,
                new ItemStack(Material.IRON_INGOT, 64), 6.0, null));
    }

    @AfterEach
    void tearDown() {
        try {
            MockBukkit.unmock();
        } catch (Throwable ignored) {
        }
    }

    private int ironInInventory() {
        return buyer.getInventory().all(Material.IRON_INGOT).values().stream().mapToInt(ItemStack::getAmount).sum();
    }

    @Test
    void partialPurchaseChargesProportionallyAndKeepsTheRestOnSale() {
        AuctionOperationResult result = service.purchaseListing(buyer, "l1", 16);
        assertTrue(result.success(), result.message());
        verify(transactions).withdrawBuyer(buyer, 16.0);
        verify(transactions).creditSeller(sellerId, 16.0);
        verify(transactions, never()).refundListingDeposit(any(), anyDouble());
        assertEquals(16, ironInInventory());
        AuctionListing remaining = listings.get("l1");
        assertEquals(48, remaining.item().getAmount());
        assertEquals(48.0, remaining.price(), 1e-9);
        assertEquals(6.0, remaining.deposit(), "deposit stays with the listing until the last item sells");
    }

    @Test
    void buyingTheWholeStackStillRemovesTheListingAndRefundsTheDeposit() {
        assertTrue(service.purchaseListing(buyer, "l1", 64).success());
        assertFalse(listings.containsKey("l1"));
        verify(transactions).refundListingDeposit(sellerId, 6.0);
        assertEquals(64, ironInInventory());
    }

    @Test
    void zeroQuantityMeansTheWholeListing() {
        assertTrue(service.purchaseListing(buyer, "l1").success());
        assertFalse(listings.containsKey("l1"));
        verify(transactions).withdrawBuyer(buyer, 64.0);
    }

    @Test
    void partialBuyingCanBeDisabled() {
        service.setPartialBuyingEnabled(false);
        AuctionOperationResult result = service.purchaseListing(buyer, "l1", 8);
        assertFalse(result.success());
        verify(transactions, never()).withdrawBuyer(any(), anyDouble());
        assertEquals(64, listings.get("l1").item().getAmount());
    }

    @Test
    void failedPaymentRestoresTheListing() {
        when(transactions.creditSeller(any(), anyDouble())).thenReturn(AuctionOperationResult.failure("boom"));
        assertFalse(service.purchaseListing(buyer, "l1", 8).success());
        verify(transactions).refundBuyer(buyer, 8.0);
        assertEquals(64, listings.get("l1").item().getAmount(), "the original listing is back on sale");
        assertEquals(0, ironInInventory());
    }

    @Test
    void marketHooksReceiveTheSoldPartWithNetAmount() {
        AtomicReference<ItemStack> soldItem = new AtomicReference<>();
        AtomicReference<Double> net = new AtomicReference<>();
        service.setMarketHooks(new MarketHooks() {
            @Override
            public void onSold(AuctionListing listing, ItemStack sold, UUID buyerId, String buyerName, double gross, double n) {
                soldItem.set(sold);
                net.set(n);
            }
        });
        when(transactions.quoteSalesTax(any(), anyDouble(), any()))
                .thenReturn(new AuctionTransactionService.TaxQuote(10.0, 1.6));
        assertTrue(service.purchaseListing(buyer, "l1", 16).success());
        assertEquals(16, soldItem.get().getAmount());
        assertEquals(14.4, net.get(), 1e-9);
    }
}
