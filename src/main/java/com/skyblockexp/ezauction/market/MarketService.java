package com.skyblockexp.ezauction.market;

import java.io.File;
import com.skyblockexp.ezauction.storage.StorageException;
import com.skyblockexp.ezauction.compat.Scheduler;
import com.skyblockexp.ezauction.config.OrdersOnlyConfig;
import com.skyblockexp.ezauction.market.timed.TimedAuctionService;
import com.skyblockexp.ezauction.model.AuctionListing;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Entry point for the market features. Owns the price history, watchlist, offline-earnings ledger and the
 * timed auctions, reacts to listing/sale events via {@link MarketHooks} and shows login summaries.
 */
public final class MarketService implements MarketHooks, Listener {

    private final List<YamlDataFile> dataFiles = new ArrayList<>();
    private final JavaPlugin plugin;
    private final MarketConfiguration configuration;
    private final MarketMessages messages;
    private final DoubleFunction<String> currency;
    private final PriceHistoryService priceHistory;
    private final WatchlistService watchlist;
    private final EarningsLedger earnings;
    private final SellerStatsService sellerStats;
    private final ExpiredListingStore expiredListings;
    private final AuditLog auditLog;
    private final FeaturedService featured;
    private volatile Supplier<List<AuctionListing>> listingSupplier = List::of;
    private Scheduler.Task flushTask;
    private TimedAuctionService timedAuctions;

    public MarketService(JavaPlugin plugin, MarketConfiguration configuration, MarketMessages messages,
            DoubleFunction<String> currency) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.messages = messages;
        this.currency = currency;
        java.io.File folder = plugin.getDataFolder();
        this.priceHistory = new PriceHistoryService(configuration.priceHistory(),
                dataFile(folder, "price-history.yml"));
        this.watchlist = new WatchlistService(configuration.watchlist(), messages,
                dataFile(folder, "watchlist.yml"), currency);
        this.earnings = new EarningsLedger(configuration.offlineEarnings(), messages,
                dataFile(folder, "offline-earnings.yml"), currency);
        this.sellerStats = new SellerStatsService(configuration.leaderboard(),
                dataFile(folder, "seller-stats.yml"));
        this.expiredListings = new ExpiredListingStore(configuration.relist(),
                dataFile(folder, "expired-listings.yml"));
        this.featured = new FeaturedService(configuration.featured(),
                dataFile(folder, "featured-listings.yml"));
        this.auditLog = new AuditLog(configuration.auditLog(), folder, plugin.getLogger());
    }

    private YamlDataFile dataFile(File folder, String name) {
        YamlDataFile file = new YamlDataFile(folder, name, plugin.getLogger());
        dataFiles.add(file);
        return file;
    }

    /**
     * Writes all market data synchronously.
     *
     * @throws StorageException if a file cannot be written
     */
    public void checkpoint() {
        saveAll();
        if (timedAuctions != null) {
            timedAuctions.save();
        }
        for (YamlDataFile file : dataFiles) {
            if (file.saveFailed()) {
                throw new StorageException("Could not save " + file.name() + '.');
            }
        }
    }

    private void saveAll() {
        priceHistory.save();
        watchlist.save();
        earnings.save();
        sellerStats.save();
        expiredListings.save();
        featured.save();
    }

    /** Source of the currently active listings (used for expiry reminders and the seller view). */
    public void setListingSupplier(Supplier<List<AuctionListing>> supplier) {
        this.listingSupplier = supplier != null ? supplier : List::of;
    }

    public List<AuctionListing> activeListings() {
        try {
            return listingSupplier.get();
        } catch (RuntimeException ex) {
            return List.of();
        }
    }

    public FeaturedService featured() {
        return featured;
    }

    public SellerStatsService sellerStats() {
        return sellerStats;
    }

    public ExpiredListingStore expiredListings() {
        return expiredListings;
    }

    public AuditLog auditLog() {
        return auditLog;
    }

    public void enable() {
        priceHistory.load();
        watchlist.load();
        earnings.load();
        sellerStats.load();
        expiredListings.load();
        featured.load();
        // Statistics and expired listings are flushed regularly and on shutdown.
        flushTask = Scheduler.runTimer(plugin, () -> {
            sellerStats.save();
            expiredListings.save();
            featured.retainOnly(activeListings().stream().map(AuctionListing::id)
                    .collect(java.util.stream.Collectors.toSet()));
            featured.save();
        }, 20L * 300L, 20L * 300L);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        if (timedAuctions != null) {
            timedAuctions.enable();
        }
    }

    public void disable() {
        saveAll();
        if (flushTask != null) {
            flushTask.cancel();
            flushTask = null;
        }
        auditLog.close();
        if (timedAuctions != null) {
            timedAuctions.disable();
        }
    }

    public void setTimedAuctions(TimedAuctionService timedAuctions) {
        this.timedAuctions = timedAuctions;
        if (timedAuctions != null && timedAuctions.dataFile() != null) {
            dataFiles.add(timedAuctions.dataFile());
        }
    }

    public MarketConfiguration configuration() {
        return configuration;
    }

    public MarketMessages messages() {
        return messages;
    }

    public PriceHistoryService priceHistory() {
        return priceHistory;
    }

    public WatchlistService watchlist() {
        return watchlist;
    }

    public EarningsLedger earnings() {
        return earnings;
    }

    public TimedAuctionService timedAuctions() {
        return timedAuctions;
    }

    public boolean categoriesEnabled() {
        return configuration.categories().enabled();
    }

    public boolean partialBuyingEnabled() {
        return configuration.partialBuying().enabled();
    }

    public String formatCurrency(double amount) {
        return currency.apply(amount);
    }

    // ------------------------------------------------------------------ hooks

    @Override
    public void onListed(AuctionListing listing, Player seller) {
        watchlist.onListed(listing.item(), listing.sellerId(), seller != null ? seller.getName() : "?", listing.price());
        auditLog.log("LISTED", "id", listing.id(), "seller", who(listing.sellerId(), seller != null ? seller.getName() : null),
                "item", WatchlistService.describe(listing.item()), "price", String.valueOf(listing.price()));
    }

    @Override
    public void onExpired(AuctionListing listing) {
        featured.remove(listing.id());
        expiredListings.onExpired(listing);
        auditLog.log("EXPIRED", "id", listing.id(), "seller", who(listing.sellerId(), null),
                "item", WatchlistService.describe(listing.item()), "price", String.valueOf(listing.price()));
    }

    @Override
    public void onCancelled(AuctionListing listing) {
        featured.remove(listing.id());
        auditLog.log("CANCELLED", "id", listing.id(), "seller", who(listing.sellerId(), null),
                "item", WatchlistService.describe(listing.item()), "price", String.valueOf(listing.price()));
    }

    private static String who(UUID id, String name) {
        String resolved = name;
        if (resolved == null && id != null) {
            org.bukkit.OfflinePlayer cached = org.bukkit.Bukkit.getOfflinePlayer(id);
            resolved = cached.getName();
        }
        return (resolved == null ? "?" : resolved) + "/" + id;
    }

    @Override
    public void onSold(AuctionListing listing, ItemStack sold, UUID buyerId, String buyerName, double gross, double net) {
        priceHistory.recordSale(sold, gross, sold.getAmount());
        watchlist.onSold(sold, listing.sellerId(), buyerId, buyerName, gross);
        earnings.recordIfOffline(listing.sellerId(), WatchlistService.describe(sold), net);
        String sellerName = org.bukkit.Bukkit.getOfflinePlayer(listing.sellerId()).getName();
        sellerStats.recordSale(listing.sellerId(), sellerName, net);
        auditLog.log("SOLD", "id", listing.id(), "seller", who(listing.sellerId(), sellerName),
                "buyer", who(buyerId, buyerName), "item", WatchlistService.describe(sold),
                "paid", String.valueOf(gross), "received", String.valueOf(net));
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // Slight delay so the summary is not buried under the join messages of other plugins.
        Scheduler.runForLater(plugin, player, () -> {
            if (player.isOnline()) {
                earnings.deliver(player);
                watchlist.deliverPending(player);
                sendReminders(player);
            }
        }, 40L);
    }

    /** Warns about listings that are about to expire and about expired listings that can be relisted. */
    private void sendReminders(Player player) {
        MarketConfiguration.ExpiryReminders reminders = configuration.expiryReminders();
        if (reminders.enabled() && player.hasPermission("ezauction.auction")) {
            long now = System.currentTimeMillis();
            long limit = now + reminders.warnMinutes() * 60_000L;
            int count = 0;
            long soonest = Long.MAX_VALUE;
            for (AuctionListing listing : activeListings()) {
                if (listing.sellerId().equals(player.getUniqueId()) && listing.expiryEpochMillis() > now
                        && listing.expiryEpochMillis() <= limit) {
                    count++;
                    soonest = Math.min(soonest, listing.expiryEpochMillis());
                }
            }
            if (count > 0) {
                long minutes = Math.max(1L, (soonest - now + 59_999L) / 60_000L);
                player.sendMessage(messages.get("reminder.expiring", "count", String.valueOf(count),
                        "minutes", String.valueOf(minutes)));
            }
        }
        // Relisting is selling, so orders-only mode does not advertise it.
        if (!OrdersOnlyConfig.isOrdersOnlyMode()
                && expiredListings.enabled() && player.hasPermission("ezauction.auction.relist")) {
            int waiting = expiredListings.list(player.getUniqueId()).size();
            if (waiting > 0) {
                player.sendMessage(messages.get("relist.reminder", "count", String.valueOf(waiting)));
            }
        }
    }

    // ------------------------------------------------------------------ GUI lore

    /**
     * Lore lines describing how a listing's price compares with recent sales. Returns an empty list when
     * price history is disabled.
     *
     * @param totalPrice price of the whole listed stack
     */
    public List<String> listingPriceLore(ItemStack item, double totalPrice) {
        List<String> lore = new ArrayList<>();
        if (!priceHistory.enabled() || !configuration.priceHistory().showInBrowser() || item == null) {
            return lore;
        }
        PriceHistoryService.Stats stats = priceHistory.statsFor(item);
        int amount = Math.max(1, item.getAmount());
        double unit = totalPrice / amount;
        if (amount > 1) {
            lore.add(messages.get("price.unit", "unit", currency.apply(unit)));
        }
        if (stats == null) {
            lore.add(messages.get("price.no-data"));
            return lore;
        }
        lore.add(messages.get("price.average", "average", currency.apply(stats.average()),
                "sales", String.valueOf(stats.sales()), "days", String.valueOf(priceHistory.windowDays())));
        double delta = stats.average() <= 0 ? 0 : (unit - stats.average()) / stats.average() * 100.0D;
        if (delta <= -5.0D) {
            lore.add(messages.get("price.below", "percent", String.valueOf(Math.round(-delta))));
        } else if (delta >= 5.0D) {
            lore.add(messages.get("price.above", "percent", String.valueOf(Math.round(delta))));
        } else {
            lore.add(messages.get("price.fair"));
        }
        return lore;
    }

    /** Lore lines for the sell menu: recent average, range and a suggested price for the stack. */
    public List<String> sellPriceLore(ItemStack item, int quantity) {
        List<String> lore = new ArrayList<>();
        if (!priceHistory.enabled() || !configuration.priceHistory().showInSellMenu() || item == null) {
            return lore;
        }
        PriceHistoryService.Stats stats = priceHistory.statsFor(item);
        if (stats == null) {
            lore.add(messages.get("price.no-data"));
            return lore;
        }
        lore.add(messages.get("price.average", "average", currency.apply(stats.average()),
                "sales", String.valueOf(stats.sales()), "days", String.valueOf(priceHistory.windowDays())));
        lore.add(messages.get("price.range", "min", currency.apply(stats.min()), "max", currency.apply(stats.max())));
        lore.add(messages.get("price.suggested", "suggested", currency.apply(stats.average() * Math.max(1, quantity)),
                "quantity", String.valueOf(Math.max(1, quantity))));
        return lore;
    }

    /** Display name of a category tab. */
    public String categoryName(com.skyblockexp.ezauction.gui.view.ListingCategory category) {
        return messages.get("category." + category.id());
    }

    static String plain(String text) {
        return ChatColor.stripColor(text).toLowerCase(Locale.ROOT);
    }
}
