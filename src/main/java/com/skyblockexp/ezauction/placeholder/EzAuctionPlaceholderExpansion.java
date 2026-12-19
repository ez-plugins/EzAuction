package com.skyblockexp.ezauction.placeholder;

import com.skyblockexp.ezauction.service.AuctionManager;
import com.skyblockexp.ezauction.EzAuctionPlugin;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.PluginDescriptionFile;

/**
 * PlaceholderAPI expansion that exposes EzAuction listing statistics.
 */
public final class EzAuctionPlaceholderExpansion extends PlaceholderExpansion {

    private final AuctionManager auctionManager;
    private final PluginDescriptionFile description;
    private volatile com.skyblockexp.ezauction.market.MarketService market;

    public EzAuctionPlaceholderExpansion(AuctionManager auctionManager, PluginDescriptionFile description) {
        this.auctionManager = Objects.requireNonNull(auctionManager, "auctionManager");
        this.description = Objects.requireNonNull(description, "description");
    }

    /** Enables the market placeholders (set once the market features have started). */
    public void setMarket(com.skyblockexp.ezauction.market.MarketService market) {
        this.market = market;
    }

    @Override
    public String getIdentifier() {
        return EzAuctionPlugin.DISPLAY_NAME.toLowerCase(Locale.ENGLISH);
    }

    @Override
    public String getAuthor() {
        List<String> authors = description.getAuthors();
        if (authors == null || authors.isEmpty()) {
            return description.getName();
        }
        return String.join(", ", authors);
    }

    @Override
    public String getVersion() {
        return description.getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer offlinePlayer, String params) {
        if (params == null || params.isEmpty()) {
            return "";
        }

        String normalized = params.toLowerCase(Locale.ENGLISH);
        UUID playerId = offlinePlayer != null ? offlinePlayer.getUniqueId() : null;
        String marketValue = marketPlaceholder(normalized, playerId);
        if (marketValue != null) {
            return marketValue;
        }

        switch (normalized) {
            case "active_listings":
            case "listings_active":
            case "listings_count":
                return Long.toString(auctionManager.countActiveListings(playerId));
            case "active_orders":
            case "orders_active":
            case "orders_count":
                return Long.toString(auctionManager.countActiveOrders(playerId));
            case "listing_limit":
            case "listings_limit":
            case "limit":
                return formatLimit(auctionManager.resolveListingLimit(playerId));
            case "listing_space":
            case "listings_remaining":
            case "listings_slots":
                return formatRemainingSlots(playerId);
            case "returns_items":
            case "returns_count":
            case "returns_pending":
                return Integer.toString(auctionManager.countPendingReturnItems(playerId));
            case "global_active_listings":
            case "global_listings":
            case "listings_global":
                return Long.toString(auctionManager.countAllActiveListings());
            case "global_active_orders":
            case "global_orders":
            case "orders_global":
                return Long.toString(auctionManager.countAllActiveOrders());
            default:
                return "";
        }
    }

    /** Placeholders of the market features; {@code null} when {@code params} is not one of them. */
    private String marketPlaceholder(String params, UUID playerId) {
        com.skyblockexp.ezauction.market.MarketService m = market;
        if (m == null) {
            return null;
        }
        switch (params) {
            case "seller_sales":
            case "seller_revenue": {
                var row = playerId == null ? null : m.sellerStats().get(playerId);
                if (params.equals("seller_sales")) {
                    return Long.toString(row == null ? 0L : row.sales());
                }
                return row == null ? m.formatCurrency(0.0D) : m.formatCurrency(row.revenue());
            }
            case "seller_revenue_raw": {
                var row = playerId == null ? null : m.sellerStats().get(playerId);
                return Double.toString(row == null ? 0.0D : row.revenue());
            }
            case "watchlist_count":
                return Integer.toString(playerId == null ? 0 : m.watchlist().list(playerId).size());
            case "relist_available":
                return Integer.toString(playerId == null ? 0 : m.expiredListings().list(playerId).size());
            case "timed_active":
                return m.timedAuctions() == null ? "0" : Integer.toString(m.timedAuctions().active().size());
            default:
                break;
        }
        // top_<rank>_<name|sales|revenue>, e.g. %ezauction_top_1_name%
        if (params.startsWith("top_")) {
            String[] parts = params.split("_");
            if (parts.length == 3) {
                try {
                    int rank = Integer.parseInt(parts[1]);
                    var rows = m.sellerStats().top(
                            com.skyblockexp.ezauction.market.SellerStatsService.Order.REVENUE, m.sellerStats().size());
                    if (rank < 1 || rank > rows.size()) {
                        return "-";
                    }
                    var row = rows.get(rank - 1);
                    return switch (parts[2]) {
                        case "name" -> row.name();
                        case "sales" -> Long.toString(row.sales());
                        case "revenue" -> m.formatCurrency(row.revenue());
                        default -> null;
                    };
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        // average_<material>, e.g. %ezauction_average_diamond%
        if (params.startsWith("average_")) {
            org.bukkit.Material material = org.bukkit.Material.matchMaterial(params.substring("average_".length()));
            if (material == null || !material.isItem()) {
                return "";
            }
            var stats = m.priceHistory().statsFor(new org.bukkit.inventory.ItemStack(material));
            return stats == null ? "-" : m.formatCurrency(stats.average());
        }
        return null;
    }

    private String formatRemainingSlots(UUID playerId) {
        int limit = auctionManager.resolveListingLimit(playerId);
        if (limit <= 0) {
            return "-1";
        }
        long activeListings = auctionManager.countActiveListings(playerId);
        long remaining = Math.max(0L, limit - activeListings);
        return Long.toString(remaining);
    }

    private String formatLimit(int limit) {
        if (limit <= 0) {
            return "-1";
        }
        return Integer.toString(limit);
    }
}
