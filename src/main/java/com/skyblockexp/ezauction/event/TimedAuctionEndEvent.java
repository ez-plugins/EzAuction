package com.skyblockexp.ezauction.event;

import java.util.UUID;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;

/**
 * Fired after a timed auction has been settled. {@link #getWinnerId()} is {@code null} when nobody bid
 * and the item went back to the seller.
 */
public class TimedAuctionEndEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String auctionId;
    private final UUID sellerId;
    private final ItemStack item;
    private final UUID winnerId;
    private final double finalPrice;

    public TimedAuctionEndEvent(String auctionId, UUID sellerId, ItemStack item, UUID winnerId, double finalPrice) {
        this.auctionId = auctionId;
        this.sellerId = sellerId;
        this.item = item != null ? item.clone() : null;
        this.winnerId = winnerId;
        this.finalPrice = finalPrice;
    }

    public String getAuctionId() {
        return auctionId;
    }

    public UUID getSellerId() {
        return sellerId;
    }

    public ItemStack getItem() {
        return item != null ? item.clone() : null;
    }

    public UUID getWinnerId() {
        return winnerId;
    }

    public double getFinalPrice() {
        return finalPrice;
    }

    public boolean wasSold() {
        return winnerId != null;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
