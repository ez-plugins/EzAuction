package com.skyblockexp.ezauction.market;

import com.skyblockexp.ezauction.model.AuctionListing;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Paid "featured" listings: for a fee a seller pins a listing to the top of the browser for a while. The fee is
 * an economy sink; features end when the time is up or the listing is gone.
 */
public final class FeaturedService {

    /** Result of trying to feature a listing. */
    public enum Result { OK, ALREADY_FEATURED, LIMIT_REACHED }

    private final MarketConfiguration.Featured settings;
    private final YamlDataFile file;
    private final Map<String, Long> until = new ConcurrentHashMap<>();
    private volatile boolean dirty;

    FeaturedService(MarketConfiguration.Featured settings, YamlDataFile file) {
        this.settings = settings;
        this.file = file;
    }

    public boolean enabled() {
        return settings.enabled();
    }

    public double price() {
        return settings.price();
    }

    public int durationHours() {
        return settings.durationHours();
    }

    public void load() {
        if (file == null) {
            return;
        }
        ConfigurationSection root = file.load().getConfigurationSection("featured");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            long end = root.getLong(id);
            if (end > 0) {
                until.put(id, end);
            }
        }
    }

    public void save() {
        if (file == null || !dirty) {
            return;
        }
        dirty = false;
        YamlConfiguration yaml = new YamlConfiguration();
        until.forEach((id, end) -> yaml.set("featured." + id, end));
        file.save(yaml);
    }

    public boolean isFeatured(String listingId) {
        if (!settings.enabled() || listingId == null) {
            return false;
        }
        Long end = until.get(listingId);
        if (end == null) {
            return false;
        }
        if (end <= System.currentTimeMillis()) {
            until.remove(listingId);
            dirty = true;
            return false;
        }
        return true;
    }

    public long remainingMillis(String listingId) {
        Long end = until.get(listingId);
        return end == null ? 0L : Math.max(0L, end - System.currentTimeMillis());
    }

    /** Drops expired features; returns how many are active. */
    public int activeCount() {
        long now = System.currentTimeMillis();
        if (until.values().removeIf(end -> end <= now)) {
            dirty = true;
        }
        return until.size();
    }

    /** Marks a listing as featured. The caller charges the fee first and refunds it if this is not {@code OK}. */
    public synchronized Result feature(String listingId) {
        if (!settings.enabled() || listingId == null) {
            return Result.LIMIT_REACHED;
        }
        if (isFeatured(listingId)) {
            return Result.ALREADY_FEATURED;
        }
        if (activeCount() >= settings.maxActive()) {
            return Result.LIMIT_REACHED;
        }
        until.put(listingId, System.currentTimeMillis() + settings.durationHours() * 3_600_000L);
        dirty = true;
        return Result.OK;
    }

    /** Forgets a listing that was sold, cancelled or expired. */
    public void remove(String listingId) {
        if (listingId != null && until.remove(listingId) != null) {
            dirty = true;
        }
    }

    /** Forgets features whose listing no longer exists. */
    public void retainOnly(Set<String> liveListingIds) {
        if (until.keySet().retainAll(liveListingIds)) {
            dirty = true;
        }
    }

    /** Moves featured listings to the front, keeping the existing order inside both groups. */
    public void promote(List<AuctionListing> listings) {
        if (!settings.enabled() || listings == null || listings.size() < 2 || until.isEmpty()) {
            return;
        }
        List<AuctionListing> featured = new ArrayList<>();
        List<AuctionListing> rest = new ArrayList<>();
        for (AuctionListing listing : listings) {
            (isFeatured(listing.id()) ? featured : rest).add(listing);
        }
        if (featured.isEmpty()) {
            return;
        }
        listings.clear();
        listings.addAll(featured);
        listings.addAll(rest);
    }

    /** Ids of active listings of {@code listings} that are featured (used by tests and placeholders). */
    public Set<String> featuredIds(List<AuctionListing> listings) {
        return listings.stream().map(AuctionListing::id).filter(this::isFeatured).collect(Collectors.toSet());
    }
}
