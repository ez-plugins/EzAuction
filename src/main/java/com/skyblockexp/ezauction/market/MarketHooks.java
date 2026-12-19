package com.skyblockexp.ezauction.market;

import com.skyblockexp.ezauction.model.AuctionListing;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Callbacks the listing service fires so the market features (price history, watchlist, offline
 * earnings) can react without being wired into the core purchase logic.
 */
public interface MarketHooks {

    MarketHooks NONE = new MarketHooks() {};

    /** A new fixed-price listing was created. */
    default void onListed(AuctionListing listing, Player seller) {}

    /** A listing ran out unsold; the item has been returned to the seller. */
    default void onExpired(AuctionListing listing) {}

    /** The seller cancelled a listing; the item has been returned. */
    default void onCancelled(AuctionListing listing) {}

    /**
     * Items from a listing were bought.
     *
     * @param listing  the listing as it was before the purchase
     * @param sold     the part that was sold (the whole item for a full purchase)
     * @param buyerId   the buyer's id (the buyer may be offline when a timed auction settles)
     * @param buyerName the buyer's name
     * @param gross    price the buyer paid
     * @param net      amount the seller actually received after tax
     */
    default void onSold(AuctionListing listing, ItemStack sold, UUID buyerId, String buyerName, double gross, double net) {}
}
