package com.skyblockexp.ezauction.market;

import com.skyblockexp.ezauction.command.AuctionSubcommand;
import com.skyblockexp.ezauction.model.AuctionListing;
import com.skyblockexp.ezauction.model.AuctionOperationResult;
import com.skyblockexp.ezauction.service.AuctionManager;
import com.skyblockexp.ezauction.transaction.AuctionTransactionHistory;
import com.skyblockexp.ezauction.transaction.AuctionTransactionHistoryEntry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /auction relist}, {@code /auction seller}, {@code /auction top} and {@code /auction inspect}.
 * All of them are plain commands, so they also work for Bedrock (Geyser) players.
 */
public final class InsightSubcommands {

    private static final int SELLER_LINES = 10;
    private static final int HISTORY_PAGE_SIZE = 8;

    private final MarketService market;
    private final AuctionManager auctionManager;
    private final AuctionTransactionHistory history;

    public InsightSubcommands(MarketService market, AuctionManager auctionManager, AuctionTransactionHistory history) {
        this.market = market;
        this.auctionManager = auctionManager;
        this.history = history;
    }

    public List<AuctionSubcommand> all() {
        return List.of(new Relist(), new Seller(), new Top(), new Inspect());
    }

    private MarketMessages msg() {
        return market.messages();
    }

    /** Finds a player by name without ever triggering a blocking Mojang lookup. */
    static OfflinePlayer findPlayer(String name) {
        if (name == null || name.isBlank() || name.length() > 16) {
            return null;
        }
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        return cached != null && cached.hasPlayedBefore() ? cached : null;
    }

    static String duration(long millis) {
        long minutes = Math.max(0L, millis / 60_000L);
        if (minutes >= 1440) {
            return (minutes / 1440) + "d " + ((minutes % 1440) / 60) + "h";
        }
        if (minutes >= 60) {
            return (minutes / 60) + "h " + (minutes % 60) + "m";
        }
        return minutes + "m";
    }

    private static List<String> playerNames(String prefix) {
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getName().toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(p.getName());
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ /auction relist

    private final class Relist implements AuctionSubcommand {
        @Override
        public String name() {
            return "relist";
        }

        @Override
        public String permission() {
            return "ezauction.auction.relist";
        }

        @Override
        public void execute(Player player, String label, String[] args) {
            ExpiredListingStore store = market.expiredListings();
            if (!store.enabled()) {
                player.sendMessage(msg().get("relist.disabled"));
                return;
            }
            if (!player.hasPermission(permission())) {
                player.sendMessage(msg().get("no-permission"));
                return;
            }
            List<ExpiredListingStore.Entry> entries = store.list(player.getUniqueId());
            if (entries.isEmpty()) {
                player.sendMessage(msg().get("relist.empty"));
                return;
            }
            if (args.length < 2 || args[1].equalsIgnoreCase("list")) {
                player.sendMessage(msg().get("relist.header", "count", String.valueOf(entries.size())));
                for (int i = 0; i < entries.size(); i++) {
                    ExpiredListingStore.Entry e = entries.get(i);
                    player.sendMessage(msg().get("relist.line", "number", String.valueOf(i + 1),
                            "item", WatchlistService.describe(e.item()), "price", market.formatCurrency(e.price()),
                            "ago", duration(System.currentTimeMillis() - e.expiredAt())));
                }
                player.sendMessage(msg().get("relist.hint", "label", label));
                return;
            }
            int index;
            try {
                index = Integer.parseInt(args[1]) - 1;
            } catch (NumberFormatException ex) {
                player.sendMessage(msg().get("relist.usage", "label", label));
                return;
            }
            if (index < 0 || index >= entries.size()) {
                player.sendMessage(msg().get("relist.invalid", "max", String.valueOf(entries.size())));
                return;
            }
            relist(player, store, entries.get(index));
        }

        private void relist(Player player, ExpiredListingStore store, ExpiredListingStore.Entry entry) {
            ItemStack item = entry.item();
            if (item == null || !player.getInventory().containsAtLeast(item, item.getAmount())) {
                player.sendMessage(msg().get("relist.missing-item", "item", WatchlistService.describe(item)));
                return;
            }
            // Take the items first, so a failed or repeated command can never create items from nothing.
            Map<Integer, ItemStack> leftover = player.getInventory().removeItem(item.clone());
            int notRemoved = leftover.values().stream().mapToInt(ItemStack::getAmount).sum();
            if (notRemoved > 0) {
                ItemStack removed = item.clone();
                removed.setAmount(item.getAmount() - notRemoved);
                if (removed.getAmount() > 0) {
                    player.getInventory().addItem(removed);
                }
                player.sendMessage(msg().get("relist.missing-item", "item", WatchlistService.describe(item)));
                return;
            }
            AuctionOperationResult result;
            try {
                result = auctionManager.createListing(player, item.clone(), entry.price(),
                        Duration.ofHours(store.durationHours()));
            } catch (RuntimeException ex) {
                result = AuctionOperationResult.failure(String.valueOf(ex.getMessage()));
            }
            if (!result.success()) {
                Map<Integer, ItemStack> back = player.getInventory().addItem(item.clone());
                back.values().forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
                player.sendMessage(msg().get("relist.failed", "reason", String.valueOf(result.message())));
                return;
            }
            store.remove(player.getUniqueId(), entry);
            player.sendMessage(msg().get("relist.done", "item", WatchlistService.describe(item),
                    "price", market.formatCurrency(entry.price())));
        }

        @Override
        public List<String> complete(Player player, String[] args) {
            if (args.length != 2) {
                return List.of();
            }
            List<String> out = new ArrayList<>();
            out.add("list");
            int n = market.expiredListings().list(player.getUniqueId()).size();
            for (int i = 1; i <= n; i++) {
                out.add(String.valueOf(i));
            }
            return out;
        }
    }

    // ------------------------------------------------------------------ /auction seller

    private final class Seller implements AuctionSubcommand {
        @Override
        public String name() {
            return "seller";
        }

        @Override
        public String permission() {
            return "ezauction.auction.seller";
        }

        @Override
        public void execute(Player player, String label, String[] args) {
            if (!player.hasPermission(permission())) {
                player.sendMessage(msg().get("no-permission"));
                return;
            }
            if (args.length < 2) {
                player.sendMessage(msg().get("seller.usage", "label", label));
                return;
            }
            OfflinePlayer target = findPlayer(args[1]);
            if (target == null) {
                player.sendMessage(msg().get("seller.unknown", "player", args[1]));
                return;
            }
            long now = System.currentTimeMillis();
            List<AuctionListing> listings = new ArrayList<>();
            for (AuctionListing listing : market.activeListings()) {
                // Team listings stay private to their team, so they are never shown here.
                if (listing.sellerId().equals(target.getUniqueId()) && !listing.isTeamListing()
                        && listing.expiryEpochMillis() > now) {
                    listings.add(listing);
                }
            }
            if (listings.isEmpty()) {
                player.sendMessage(msg().get("seller.none", "player", String.valueOf(target.getName())));
                return;
            }
            listings.sort(Comparator.comparingLong(AuctionListing::expiryEpochMillis));
            player.sendMessage(msg().get("seller.header", "player", String.valueOf(target.getName()),
                    "count", String.valueOf(listings.size())));
            int shown = 0;
            for (AuctionListing listing : listings) {
                if (shown++ >= SELLER_LINES) {
                    player.sendMessage(msg().get("seller.more", "count", String.valueOf(listings.size() - SELLER_LINES)));
                    break;
                }
                player.sendMessage(msg().get("seller.line", "item", WatchlistService.describe(listing.item()),
                        "price", market.formatCurrency(listing.price()),
                        "ends", duration(listing.expiryEpochMillis() - now)));
            }
        }

        @Override
        public List<String> complete(Player player, String[] args) {
            return args.length == 2 ? playerNames(args[1]) : List.of();
        }
    }

    // ------------------------------------------------------------------ /auction top

    private final class Top implements AuctionSubcommand {
        @Override
        public String name() {
            return "top";
        }

        @Override
        public String permission() {
            return "ezauction.auction.top";
        }

        @Override
        public void execute(Player player, String label, String[] args) {
            SellerStatsService stats = market.sellerStats();
            if (!stats.enabled()) {
                player.sendMessage(msg().get("top.disabled"));
                return;
            }
            if (!player.hasPermission(permission())) {
                player.sendMessage(msg().get("no-permission"));
                return;
            }
            boolean bySales = args.length > 1 && args[1].equalsIgnoreCase("sales");
            List<SellerStatsService.Row> rows = stats.top(
                    bySales ? SellerStatsService.Order.SALES : SellerStatsService.Order.REVENUE, stats.size());
            if (rows.isEmpty()) {
                player.sendMessage(msg().get("top.empty"));
                return;
            }
            player.sendMessage(msg().get(bySales ? "top.header-sales" : "top.header-revenue"));
            int rank = 1;
            for (SellerStatsService.Row row : rows) {
                player.sendMessage(msg().get("top.line", "rank", String.valueOf(rank++), "player", row.name(),
                        "sales", String.valueOf(row.sales()), "revenue", market.formatCurrency(row.revenue())));
            }
        }

        @Override
        public List<String> complete(Player player, String[] args) {
            return args.length == 2 ? List.of("revenue", "sales") : List.of();
        }
    }

    // ------------------------------------------------------------------ /auction inspect

    private final class Inspect implements AuctionSubcommand {
        @Override
        public String name() {
            return "inspect";
        }

        @Override
        public String permission() {
            return "ezauction.admin.inspect";
        }

        @Override
        public void execute(Player player, String label, String[] args) {
            if (!market.configuration().adminInspect().enabled()) {
                player.sendMessage(msg().get("inspect.disabled"));
                return;
            }
            // Always checked: this exposes other players' purchase history.
            if (!player.hasPermission(permission())) {
                player.sendMessage(msg().get("no-permission"));
                return;
            }
            if (args.length < 2) {
                player.sendMessage(msg().get("inspect.usage", "label", label));
                return;
            }
            OfflinePlayer target = findPlayer(args[1]);
            if (target == null) {
                player.sendMessage(msg().get("seller.unknown", "player", args[1]));
                return;
            }
            int page = 1;
            if (args.length > 2) {
                try {
                    page = Math.max(1, Integer.parseInt(args[2]));
                } catch (NumberFormatException ex) {
                    player.sendMessage(msg().get("inspect.usage", "label", label));
                    return;
                }
            }
            List<AuctionTransactionHistoryEntry> entries = history.getHistory(target.getUniqueId());
            int pages = Math.max(1, (entries.size() + HISTORY_PAGE_SIZE - 1) / HISTORY_PAGE_SIZE);
            page = Math.min(page, pages);
            long active = market.activeListings().stream()
                    .filter(l -> l.sellerId().equals(target.getUniqueId())).count();
            player.sendMessage(msg().get("inspect.header", "player", String.valueOf(target.getName()),
                    "page", String.valueOf(page), "pages", String.valueOf(pages), "active", String.valueOf(active)));
            if (entries.isEmpty()) {
                player.sendMessage(msg().get("inspect.empty"));
                return;
            }
            int from = (page - 1) * HISTORY_PAGE_SIZE;
            int to = Math.min(entries.size(), from + HISTORY_PAGE_SIZE);
            for (AuctionTransactionHistoryEntry entry : entries.subList(from, to)) {
                player.sendMessage(msg().get("inspect.line", "type", String.valueOf(entry.type()),
                        "item", WatchlistService.describe(entry.item()), "price", market.formatCurrency(entry.price()),
                        "other", String.valueOf(entry.counterpartName()),
                        "ago", duration(System.currentTimeMillis() - entry.timestamp())));
            }
        }

        @Override
        public List<String> complete(Player player, String[] args) {
            return args.length == 2 ? playerNames(args[1]) : List.of();
        }
    }
}
