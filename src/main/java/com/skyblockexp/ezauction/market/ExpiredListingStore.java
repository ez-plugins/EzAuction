package com.skyblockexp.ezauction.market;

import com.skyblockexp.ezauction.model.AuctionListing;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

/**
 * Remembers listings that expired unsold (item, price) so the seller can put them back on sale with
 * {@code /auction relist}. The item itself has already been returned to the player (or their pending
 * returns); relisting takes it from their inventory again, so nothing can be duplicated.
 */
public final class ExpiredListingStore {

    /** An expired listing that can be relisted. */
    public record Entry(ItemStack item, double price, long expiredAt) {
        public Entry {
            item = item == null ? null : item.clone();
        }

        @Override
        public ItemStack item() {
            return item == null ? null : item.clone();
        }
    }

    private final MarketConfiguration.Relist settings;
    private final YamlDataFile file;
    private final Map<UUID, List<Entry>> entries = new ConcurrentHashMap<>();
    private volatile boolean dirty;

    ExpiredListingStore(MarketConfiguration.Relist settings, YamlDataFile file) {
        this.settings = settings;
        this.file = file;
    }

    public boolean enabled() {
        return settings.enabled();
    }

    public int durationHours() {
        return settings.durationHours();
    }

    public void load() {
        if (file == null) {
            return;
        }
        ConfigurationSection root = file.load().getConfigurationSection("expired");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            try {
                UUID id = UUID.fromString(key);
                List<Entry> list = new ArrayList<>();
                for (Map<?, ?> raw : root.getMapList(key)) {
                    Object item = raw.get("item");
                    Object price = raw.get("price");
                    Object at = raw.get("at");
                    if (item instanceof ItemStack stack && price instanceof Number p && at instanceof Number t
                            && Double.isFinite(p.doubleValue()) && p.doubleValue() > 0) {
                        list.add(new Entry(stack, p.doubleValue(), t.longValue()));
                    }
                }
                if (!list.isEmpty()) {
                    entries.put(id, list);
                }
            } catch (IllegalArgumentException ignored) {
                // corrupt key
            }
        }
    }

    public void save() {
        if (file == null || !dirty) {
            return;
        }
        dirty = false;
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, List<Entry>> e : entries.entrySet()) {
            List<Map<String, Object>> out = new ArrayList<>();
            synchronized (e.getValue()) {
                for (Entry entry : e.getValue()) {
                    out.add(Map.of("item", entry.item(), "price", entry.price(), "at", entry.expiredAt()));
                }
            }
            if (!out.isEmpty()) {
                yaml.set("expired." + e.getKey(), out);
            }
        }
        file.save(yaml);
    }

    /** Remembers an expired listing; the oldest entries beyond the per-player cap are dropped. */
    public void onExpired(AuctionListing listing) {
        if (!settings.enabled() || listing == null || listing.item() == null || listing.price() <= 0) {
            return;
        }
        List<Entry> list = entries.computeIfAbsent(listing.sellerId(), id -> new ArrayList<>());
        synchronized (list) {
            list.add(0, new Entry(listing.item(), listing.price(), System.currentTimeMillis()));
            while (list.size() > settings.maxPerPlayer()) {
                list.remove(list.size() - 1);
            }
        }
        dirty = true;
    }

    /** Current (non-stale) entries for a player, newest first. */
    public List<Entry> list(UUID playerId) {
        List<Entry> list = playerId == null ? null : entries.get(playerId);
        if (list == null) {
            return List.of();
        }
        long cutoff = System.currentTimeMillis() - settings.retentionDays() * 86_400_000L;
        synchronized (list) {
            if (list.removeIf(e -> e.expiredAt() < cutoff)) {
                dirty = true;
            }
            return new ArrayList<>(list);
        }
    }

    /** Removes {@code entry} (matched by identity of its values); returns whether it was still present. */
    public boolean remove(UUID playerId, Entry entry) {
        List<Entry> list = playerId == null ? null : entries.get(playerId);
        if (list == null) {
            return false;
        }
        synchronized (list) {
            boolean removed = list.removeIf(e -> e.expiredAt() == entry.expiredAt() && e.price() == entry.price()
                    && e.item().isSimilar(entry.item()));
            if (removed) {
                dirty = true;
            }
            return removed;
        }
    }
}
