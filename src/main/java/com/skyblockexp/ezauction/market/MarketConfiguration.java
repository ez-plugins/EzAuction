package com.skyblockexp.ezauction.market;

import org.bukkit.configuration.ConfigurationSection;

/**
 * Immutable settings for the market-insight features (price history, categories, watchlist,
 * offline earnings, partial buying and timed bidding). Loaded from the {@code market} section of
 * {@code auction.yml}; every feature has its own toggle and works with defaults out of the box.
 */
public final class MarketConfiguration {

    public record PriceHistory(boolean enabled, int maxSamplesPerItem, int windowDays, boolean showInBrowser,
            boolean showInSellMenu) {}

    public record Categories(boolean enabled) {}

    public record Watchlist(boolean enabled, int maxEntries, boolean notifyOnListed, boolean notifyOnSold,
            int maxPendingNotifications) {}

    public record OfflineEarnings(boolean enabled, int maxDetailLines) {}

    public record PartialBuying(boolean enabled) {}

    public record TimedAuctions(boolean enabled, long minDurationMinutes, long maxDurationMinutes,
            long defaultDurationMinutes, double minIncrementPercent, double minIncrementFlat,
            int antiSnipeSeconds, int antiSnipeExtendSeconds, int maxPerPlayer) {}

    public record ExpiryReminders(boolean enabled, int warnMinutes) {}

    public record Relist(boolean enabled, int retentionDays, int maxPerPlayer, int durationHours) {}

    public record Leaderboard(boolean enabled, int size) {}

    public record AuditLogSettings(boolean enabled, int maxSizeKb) {}

    public record AdminInspect(boolean enabled) {}

    public record Gifting(boolean enabled, boolean requireConfirm, int confirmSeconds) {}

    public record Featured(boolean enabled, double price, int durationHours, int maxActive) {}

    private final Gifting gifting;
    private final Featured featured;
    private final ExpiryReminders expiryReminders;
    private final Relist relist;
    private final Leaderboard leaderboard;
    private final AuditLogSettings auditLog;
    private final AdminInspect adminInspect;
    private final PriceHistory priceHistory;
    private final Categories categories;
    private final Watchlist watchlist;
    private final OfflineEarnings offlineEarnings;
    private final PartialBuying partialBuying;
    private final TimedAuctions timedAuctions;

    public MarketConfiguration(PriceHistory priceHistory, Categories categories, Watchlist watchlist,
            OfflineEarnings offlineEarnings, PartialBuying partialBuying, TimedAuctions timedAuctions,
            ExpiryReminders expiryReminders, Relist relist, Leaderboard leaderboard, AuditLogSettings auditLog,
            AdminInspect adminInspect, Gifting gifting, Featured featured) {
        this.gifting = gifting;
        this.featured = featured;
        this.expiryReminders = expiryReminders;
        this.relist = relist;
        this.leaderboard = leaderboard;
        this.auditLog = auditLog;
        this.adminInspect = adminInspect;
        this.priceHistory = priceHistory;
        this.categories = categories;
        this.watchlist = watchlist;
        this.offlineEarnings = offlineEarnings;
        this.partialBuying = partialBuying;
        this.timedAuctions = timedAuctions;
    }

    public Gifting gifting() {
        return gifting;
    }

    public Featured featured() {
        return featured;
    }

    public ExpiryReminders expiryReminders() {
        return expiryReminders;
    }

    public Relist relist() {
        return relist;
    }

    public Leaderboard leaderboard() {
        return leaderboard;
    }

    public AuditLogSettings auditLog() {
        return auditLog;
    }

    public AdminInspect adminInspect() {
        return adminInspect;
    }

    public PriceHistory priceHistory() {
        return priceHistory;
    }

    public Categories categories() {
        return categories;
    }

    public Watchlist watchlist() {
        return watchlist;
    }

    public OfflineEarnings offlineEarnings() {
        return offlineEarnings;
    }

    public PartialBuying partialBuying() {
        return partialBuying;
    }

    public TimedAuctions timedAuctions() {
        return timedAuctions;
    }

    /** Defaults used when {@code auction.yml} has no {@code market} section (e.g. an older config file). */
    public static MarketConfiguration defaults() {
        return from(null);
    }

    public static MarketConfiguration from(ConfigurationSection root) {
        ConfigurationSection ph = section(root, "price-history");
        ConfigurationSection cat = section(root, "categories");
        ConfigurationSection watch = section(root, "watchlist");
        ConfigurationSection earn = section(root, "offline-earnings");
        ConfigurationSection part = section(root, "partial-buying");
        ConfigurationSection timed = section(root, "timed-auctions");
        ConfigurationSection remind = section(root, "expiry-reminders");
        ConfigurationSection relistSection = section(root, "relist");
        ConfigurationSection board = section(root, "leaderboard");
        ConfigurationSection audit = section(root, "audit-log");
        ConfigurationSection inspect = section(root, "admin-inspect");
        ConfigurationSection gift = section(root, "gifting");
        ConfigurationSection feat = section(root, "featured");
        long minMinutes = Math.max(1L, getLong(timed, "min-duration-minutes", 10L));
        long maxMinutes = Math.max(minMinutes, getLong(timed, "max-duration-minutes", 7L * 24L * 60L));
        long defMinutes = Math.max(minMinutes, Math.min(maxMinutes, getLong(timed, "default-duration-minutes", 24L * 60L)));
        return new MarketConfiguration(
                new PriceHistory(getBool(ph, "enabled", true),
                        Math.max(5, getInt(ph, "max-samples-per-item", 100)),
                        Math.max(1, getInt(ph, "window-days", 7)),
                        getBool(ph, "show-in-browser", true),
                        getBool(ph, "show-in-sell-menu", true)),
                new Categories(getBool(cat, "enabled", true)),
                new Watchlist(getBool(watch, "enabled", true),
                        Math.max(1, getInt(watch, "max-entries", 27)),
                        getBool(watch, "notify-on-listed", true),
                        getBool(watch, "notify-on-sold", true),
                        Math.max(1, getInt(watch, "max-pending-notifications", 20))),
                new OfflineEarnings(getBool(earn, "enabled", true), Math.max(0, getInt(earn, "max-detail-lines", 5))),
                new PartialBuying(getBool(part, "enabled", true)),
                new TimedAuctions(getBool(timed, "enabled", true), minMinutes, maxMinutes, defMinutes,
                        Math.max(0.0D, getDouble(timed, "min-increment-percent", 5.0D)),
                        Math.max(0.0D, getDouble(timed, "min-increment-flat", 1.0D)),
                        Math.max(0, getInt(timed, "anti-snipe-seconds", 30)),
                        Math.max(0, getInt(timed, "anti-snipe-extend-seconds", 30)),
                        Math.max(1, getInt(timed, "max-per-player", 5))),
                new ExpiryReminders(getBool(remind, "enabled", true),
                        Math.max(1, Math.min(10080, getInt(remind, "warn-minutes", 60)))),
                new Relist(getBool(relistSection, "enabled", true),
                        Math.max(1, Math.min(365, getInt(relistSection, "retention-days", 14))),
                        Math.max(1, Math.min(100, getInt(relistSection, "max-per-player", 10))),
                        Math.max(1, Math.min(24 * 30, getInt(relistSection, "duration-hours", 24)))),
                new Leaderboard(getBool(board, "enabled", true),
                        Math.max(1, Math.min(50, getInt(board, "size", 10)))),
                new AuditLogSettings(getBool(audit, "enabled", true),
                        Math.max(64, getInt(audit, "max-size-kb", 5120))),
                new AdminInspect(getBool(inspect, "enabled", true)),
                new Gifting(getBool(gift, "enabled", true), getBool(gift, "require-confirm", true),
                        Math.max(5, Math.min(300, getInt(gift, "confirm-seconds", 15)))),
                new Featured(getBool(feat, "enabled", true),
                        Math.max(0.0D, Math.min(1.0E9D, getDouble(feat, "price", 500.0D))),
                        Math.max(1, Math.min(24 * 30, getInt(feat, "duration-hours", 24))),
                        Math.max(1, Math.min(100, getInt(feat, "max-active", 5)))));
    }

    private static ConfigurationSection section(ConfigurationSection root, String path) {
        return root != null ? root.getConfigurationSection(path) : null;
    }

    private static boolean getBool(ConfigurationSection s, String key, boolean def) {
        return s != null ? s.getBoolean(key, def) : def;
    }

    private static int getInt(ConfigurationSection s, String key, int def) {
        return s != null ? s.getInt(key, def) : def;
    }

    private static long getLong(ConfigurationSection s, String key, long def) {
        return s != null ? s.getLong(key, def) : def;
    }

    private static double getDouble(ConfigurationSection s, String key, double def) {
        return s != null ? s.getDouble(key, def) : def;
    }
}
