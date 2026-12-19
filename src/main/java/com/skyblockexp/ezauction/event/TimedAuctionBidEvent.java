package com.skyblockexp.ezauction.event;

import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;

/**
 * Fired before a bid on a timed auction is accepted. Cancelling it rejects the bid and nothing is charged.
 */
public class TimedAuctionBidEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final String auctionId;
    private final UUID sellerId;
    private final ItemStack item;
    private final Player bidder;
    private final double amount;
    private boolean cancelled;

    public TimedAuctionBidEvent(String auctionId, UUID sellerId, ItemStack item, Player bidder, double amount) {
        this.auctionId = auctionId;
        this.sellerId = sellerId;
        this.item = item != null ? item.clone() : null;
        this.bidder = bidder;
        this.amount = amount;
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

    public Player getBidder() {
        return bidder;
    }

    public double getAmount() {
        return amount;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
