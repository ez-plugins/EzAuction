package com.skyblockexp.ezauction.market.timed;

import java.util.UUID;
import org.bukkit.inventory.ItemStack;

/**
 * A timed-bidding listing: the highest bid when the clock runs out wins the item. Bid money is held
 * in escrow (withdrawn from the bidder) and returned when the bidder is outbid.
 */
public final class TimedAuction {

    private final String id;
    private final UUID sellerId;
    private final String sellerName;
    private final ItemStack item;
    private final double startingBid;
    private volatile long endMillis;
    private volatile UUID highestBidderId;
    private volatile String highestBidderName;
    private volatile double highestBid;
    private volatile int bidCount;

    public TimedAuction(String id, UUID sellerId, String sellerName, ItemStack item, double startingBid,
            long endMillis) {
        this.id = id;
        this.sellerId = sellerId;
        this.sellerName = sellerName;
        this.item = item.clone();
        this.startingBid = startingBid;
        this.endMillis = endMillis;
    }

    public String id() {
        return id;
    }

    public UUID sellerId() {
        return sellerId;
    }

    public String sellerName() {
        return sellerName;
    }

    public ItemStack item() {
        return item.clone();
    }

    public double startingBid() {
        return startingBid;
    }

    public long endMillis() {
        return endMillis;
    }

    public UUID highestBidderId() {
        return highestBidderId;
    }

    public String highestBidderName() {
        return highestBidderName;
    }

    /** Current highest bid, or {@code 0} when nobody has bid yet. */
    public double highestBid() {
        return highestBid;
    }

    public int bidCount() {
        return bidCount;
    }

    public boolean hasBids() {
        return highestBidderId != null;
    }

    public boolean isEnded(long now) {
        return now >= endMillis;
    }

    /** Price a new bid is measured against: the highest bid, or the starting bid when there are none. */
    public double currentPrice() {
        return hasBids() ? highestBid : startingBid;
    }

    synchronized void applyBid(UUID bidderId, String bidderName, double amount) {
        this.highestBidderId = bidderId;
        this.highestBidderName = bidderName;
        this.highestBid = amount;
        this.bidCount++;
    }

    synchronized void restoreBid(UUID bidderId, String bidderName, double amount, int count) {
        this.highestBidderId = bidderId;
        this.highestBidderName = bidderName;
        this.highestBid = amount;
        this.bidCount = count;
    }

    void extendTo(long newEndMillis) {
        if (newEndMillis > endMillis) {
            this.endMillis = newEndMillis;
        }
    }
}
