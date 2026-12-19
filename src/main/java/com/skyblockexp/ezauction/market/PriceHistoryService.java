package com.skyblockexp.ezauction.market;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

/**
 * Records completed sales (per-item unit price) and answers "what does this usually sell for?".
 * Data is kept per item key (see {@link ItemKeys}) as a bounded ring of recent samples.
 */
public final class PriceHistoryService {

    /** One completed sale: price per single item, how many items changed hands and when. */
    public record Sample(double unitPrice, int quantity, long timestamp) {}

    /** Aggregated view over the samples inside the configured window. */
    public record Stats(double average, double min, double max, double last, int sales) {}

    private final MarketConfiguration.PriceHistory settings;
    private final YamlDataFile file;
    private final Map<String, Deque<Sample>> samples = new ConcurrentHashMap<>();

    public PriceHistoryService(MarketConfiguration.PriceHistory settings, YamlDataFile file) {
        this.settings = settings;
        this.file = file;
    }

    public boolean enabled() {
        return settings.enabled();
    }

    public int windowDays() {
        return settings.windowDays();
    }

    public void load() {
        if (file == null) {
            return;
        }
        YamlConfiguration yaml = file.load();
        ConfigurationSection root = yaml.getConfigurationSection("items");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            List<String> rows = root.getStringList(key);
            Deque<Sample> deque = new ArrayDeque<>();
            for (String row : rows) {
                String[] parts = row.split(",");
                if (parts.length != 3) {
                    continue;
                }
                try {
                    deque.addLast(new Sample(Double.parseDouble(parts[0]), Integer.parseInt(parts[1]),
                            Long.parseLong(parts[2])));
                } catch (NumberFormatException ignored) {
                    // skip corrupt row
                }
            }
            if (!deque.isEmpty()) {
                samples.put(unescape(key), deque);
            }
        }
    }

    public void save() {
        if (file == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<String, Deque<Sample>> entry : new TreeMap<>(samples).entrySet()) {
            List<String> rows = new ArrayList<>();
            synchronized (entry.getValue()) {
                for (Sample s : entry.getValue()) {
                    rows.add(s.unitPrice() + "," + s.quantity() + "," + s.timestamp());
                }
            }
            yaml.set("items." + escape(entry.getKey()), rows);
        }
        file.save(yaml);
    }

    /** Records a sale of {@code quantity} items for {@code totalPrice}. */
    public void recordSale(ItemStack item, double totalPrice, int quantity) {
        recordSale(item, totalPrice, quantity, System.currentTimeMillis());
    }

    public void recordSale(ItemStack item, double totalPrice, int quantity, long timestamp) {
        if (!settings.enabled() || item == null || quantity <= 0 || totalPrice <= 0) {
            return;
        }
        recordSale(ItemKeys.of(item), totalPrice / quantity, quantity, timestamp);
        save();
    }

    void recordSale(String key, double unitPrice, int quantity, long timestamp) {
        Deque<Sample> deque = samples.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            deque.addLast(new Sample(unitPrice, quantity, timestamp));
            while (deque.size() > settings.maxSamplesPerItem()) {
                deque.removeFirst();
            }
        }
    }

    /** Statistics for the item inside the history window, or {@code null} when there is no data. */
    public Stats statsFor(ItemStack item) {
        if (!settings.enabled() || item == null) {
            return null;
        }
        return statsFor(ItemKeys.of(item), System.currentTimeMillis());
    }

    Stats statsFor(String key, long now) {
        Deque<Sample> deque = samples.get(key);
        if (deque == null) {
            return null;
        }
        long cutoff = now - settings.windowDays() * 86_400_000L;
        double weighted = 0;
        long qty = 0;
        double min = Double.MAX_VALUE;
        double max = 0;
        double last = 0;
        long lastTs = Long.MIN_VALUE;
        int count = 0;
        synchronized (deque) {
            for (Sample s : deque) {
                if (s.timestamp() < cutoff) {
                    continue;
                }
                weighted += s.unitPrice() * s.quantity();
                qty += s.quantity();
                min = Math.min(min, s.unitPrice());
                max = Math.max(max, s.unitPrice());
                if (s.timestamp() >= lastTs) {
                    lastTs = s.timestamp();
                    last = s.unitPrice();
                }
                count++;
            }
        }
        if (count == 0 || qty == 0) {
            return null;
        }
        return new Stats(weighted / qty, min, max, last, count);
    }

    private static String escape(String key) {
        return key.replace(".", "%2E");
    }

    private static String unescape(String key) {
        return key.replace("%2E", ".");
    }
}
