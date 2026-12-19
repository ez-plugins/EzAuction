package com.skyblockexp.ezauction.market;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleFunction;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/**
 * Tracks what sellers earned while offline. The money itself is paid out immediately through Vault
 * (the claim system only stores items), so this ledger only remembers a summary to show on login:
 * "You earned $X from N sales while you were away".
 */
public final class EarningsLedger {

    /** Totals shown to the player on their next login. */
    public record Summary(int sales, double total, List<String> details) {}

    private static final class Entry {
        int sales;
        double total;
        final List<String> details = Collections.synchronizedList(new ArrayList<>());
    }

    private static final int MAX_STORED_DETAILS = 25;

    private final MarketConfiguration.OfflineEarnings settings;
    private final MarketMessages messages;
    private final YamlDataFile file;
    private final DoubleFunction<String> currency;
    private final Map<UUID, Entry> entries = new ConcurrentHashMap<>();

    EarningsLedger(MarketConfiguration.OfflineEarnings settings, MarketMessages messages, YamlDataFile file,
            DoubleFunction<String> currency) {
        this.settings = settings;
        this.messages = messages;
        this.file = file;
        this.currency = currency;
    }

    public boolean enabled() {
        return settings.enabled();
    }

    public void load() {
        if (file == null) {
            return;
        }
        ConfigurationSection root = file.load().getConfigurationSection("earnings");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            Entry entry = new Entry();
            entry.sales = s.getInt("sales");
            entry.total = s.getDouble("total");
            entry.details.addAll(s.getStringList("details"));
            try {
                if (entry.sales > 0) {
                    entries.put(UUID.fromString(id), entry);
                }
            } catch (IllegalArgumentException ignored) {
                // skip corrupt id
            }
        }
    }

    public void save() {
        if (file == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        entries.forEach((id, entry) -> {
            yaml.set("earnings." + id + ".sales", entry.sales);
            yaml.set("earnings." + id + ".total", entry.total);
            synchronized (entry.details) {
                yaml.set("earnings." + id + ".details", new ArrayList<>(entry.details));
            }
        });
        file.save(yaml);
    }

    /**
     * Remembers a sale that paid {@code netAmount} to the seller. Does nothing while the seller is
     * online, since they already received the instant sale message.
     */
    public void recordIfOffline(UUID seller, String itemDescription, double netAmount) {
        if (!settings.enabled() || seller == null) {
            return;
        }
        Player online = Bukkit.getPlayer(seller);
        if (online != null && online.isOnline()) {
            return;
        }
        record(seller, itemDescription, netAmount);
    }

    void record(UUID seller, String itemDescription, double netAmount) {
        Entry entry = entries.computeIfAbsent(seller, id -> new Entry());
        synchronized (entry) {
            entry.sales++;
            entry.total += netAmount;
            entry.details.add(itemDescription + "|" + currency.apply(netAmount));
            while (entry.details.size() > MAX_STORED_DETAILS) {
                entry.details.remove(0);
            }
        }
        save();
    }

    public Summary peek(UUID seller) {
        Entry entry = entries.get(seller);
        if (entry == null) {
            return null;
        }
        synchronized (entry) {
            return new Summary(entry.sales, entry.total, new ArrayList<>(entry.details));
        }
    }

    /** Shows and clears the player's offline earnings. */
    public void deliver(Player player) {
        if (!settings.enabled() || player == null) {
            return;
        }
        Entry entry = entries.remove(player.getUniqueId());
        if (entry == null || entry.sales <= 0) {
            return;
        }
        player.sendMessage(messages.get("earnings.summary", "total", currency.apply(entry.total),
                "sales", String.valueOf(entry.sales), "sales-suffix", entry.sales == 1 ? "" : "s"));
        List<String> details;
        synchronized (entry) {
            details = new ArrayList<>(entry.details);
        }
        int shown = Math.min(settings.maxDetailLines(), details.size());
        for (int i = details.size() - shown; i < details.size(); i++) {
            String[] parts = details.get(i).split("\\|", 2);
            player.sendMessage(messages.get("earnings.line", "item", parts[0],
                    "amount", parts.length > 1 ? parts[1] : ""));
        }
        if (details.size() < entry.sales || shown < details.size()) {
            int hidden = entry.sales - shown;
            if (hidden > 0) {
                player.sendMessage(messages.get("earnings.more", "count", String.valueOf(hidden)));
            }
        }
        save();
    }
}
