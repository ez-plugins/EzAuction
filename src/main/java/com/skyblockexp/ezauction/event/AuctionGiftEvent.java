package com.skyblockexp.ezauction.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;

/**
 * Fired before a player gifts an item to another player with {@code /auction gift}. Cancelling it keeps the
 * item with the sender.
 */
public class AuctionGiftEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player sender;
    private final Player recipient;
    private final ItemStack item;
    private boolean cancelled;

    public AuctionGiftEvent(Player sender, Player recipient, ItemStack item) {
        this.sender = sender;
        this.recipient = recipient;
        this.item = item != null ? item.clone() : null;
    }

    public Player getSender() {
        return sender;
    }

    public Player getRecipient() {
        return recipient;
    }

    /** A copy of the gifted stack. */
    public ItemStack getItem() {
        return item != null ? item.clone() : null;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
