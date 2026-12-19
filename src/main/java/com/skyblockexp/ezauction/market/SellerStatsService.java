package com.skyblockexp.ezauction.market;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Lifetime sales statistics per seller (number of sales and revenue after tax). Feeds
 * {@code /auction top} and the PlaceholderAPI leaderboard placeholders.
 */
public final class SellerStatsService {

    /** One row of the leaderboard. */
    public record Row(UUID id, String name, long sales, double revenue) {}

    /** Ordering of the leaderboard. */
    public enum Order { REVENUE, SALES }

    private static final class Stat {
        volatile String name;
        long sales;
        double revenue;
    }

    private final MarketConfiguration.Leaderboard settings;
    private final YamlDataFile file;
    private final Map<UUID, Stat> stats = new ConcurrentHashMap<>();
    private volatile boolean dirty;

    SellerStatsService(MarketConfiguration.Leaderboard settings, YamlDataFile file) {
        this.settings = settings;
        this.file = file;
    }

    public boolean enabled() {
        return settings.enabled();
    }

    public int size() {
        return settings.size();
    }

    public void load() {
        if (file == null) {
            return;
        }
        ConfigurationSection root = file.load().getConfigurationSection("sellers");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(key);
            if (s == null) {
                continue;
            }
            try {
                Stat stat = new Stat();
                stat.name = s.getString("name", "?");
                stat.sales = Math.max(0L, s.getLong("sales"));
                double revenue = s.getDouble("revenue");
                stat.revenue = Double.isFinite(revenue) ? Math.max(0.0D, revenue) : 0.0D;
                stats.put(UUID.fromString(key), stat);
            } catch (IllegalArgumentException ignored) {
                // Skip corrupt entries instead of failing the whole load.
            }
        }
    }

    public void save() {
        if (file == null || !dirty) {
            return;
        }
        dirty = false;
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, Stat> e : stats.entrySet()) {
            Stat s = e.getValue();
            synchronized (s) {
                String base = "sellers." + e.getKey();
                yaml.set(base + ".name", s.name);
                yaml.set(base + ".sales", s.sales);
                yaml.set(base + ".revenue", s.revenue);
            }
        }
        file.save(yaml);
    }

    /** Records a completed sale. Ignored when the feature is disabled or the values are not sane. */
    public void recordSale(UUID sellerId, String sellerName, double net) {
        if (!settings.enabled() || sellerId == null || !Double.isFinite(net) || net < 0) {
            return;
        }
        Stat stat = stats.computeIfAbsent(sellerId, id -> new Stat());
        synchronized (stat) {
            stat.sales++;
            stat.revenue += net;
            if (sellerName != null && !sellerName.isBlank() && !sellerName.equals("?")) {
                stat.name = sellerName;
            }
        }
        dirty = true;
    }

    /** Top {@code limit} sellers, best first. */
    public List<Row> top(Order order, int limit) {
        List<Row> rows = new ArrayList<>();
        for (Map.Entry<UUID, Stat> e : stats.entrySet()) {
            Stat s = e.getValue();
            synchronized (s) {
                rows.add(new Row(e.getKey(), s.name == null ? "?" : s.name, s.sales, s.revenue));
            }
        }
        Comparator<Row> byRevenue = Comparator.comparingDouble(Row::revenue).reversed();
        Comparator<Row> bySales = Comparator.comparingLong(Row::sales).reversed();
        rows.sort(order == Order.SALES ? bySales.thenComparing(byRevenue) : byRevenue.thenComparing(bySales));
        int cap = Math.max(0, Math.min(limit, rows.size()));
        return new ArrayList<>(rows.subList(0, cap));
    }

    /** Stats of one seller, or {@code null} when they never sold anything. */
    public Row get(UUID id) {
        Stat s = id == null ? null : stats.get(id);
        if (s == null) {
            return null;
        }
        synchronized (s) {
            return new Row(id, s.name == null ? "?" : s.name, s.sales, s.revenue);
        }
    }
}
