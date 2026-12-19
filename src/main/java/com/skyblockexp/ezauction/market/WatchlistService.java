package com.skyblockexp.ezauction.market;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleFunction;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Per-player watchlist of materials. Online watchers are told immediately when a watched item is
 * listed or sold; offline watchers get a queued summary on their next login.
 */
public final class WatchlistService {

    public enum AddResult { ADDED, ALREADY_WATCHING, LIMIT_REACHED }

    private enum EventType { LISTED, SOLD }

    private record Pending(EventType type, String item, String price, String actor) {
        String serialize() {
            return type.name() + "|" + clean(item) + "|" + clean(price) + "|" + clean(actor);
        }

        static Pending parse(String raw) {
            String[] p = raw.split("\\|", -1);
            if (p.length != 4) {
                return null;
            }
            try {
                return new Pending(EventType.valueOf(p[0]), p[1], p[2], p[3]);
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }

        private static String clean(String s) {
            return s == null ? "" : s.replace("|", "/");
        }
    }

    private final MarketConfiguration.Watchlist settings;
    private final MarketMessages messages;
    private final YamlDataFile file;
    private final DoubleFunction<String> currency;
    private final Map<UUID, Set<Material>> watched = new ConcurrentHashMap<>();
    private final Map<UUID, List<Pending>> pending = new ConcurrentHashMap<>();

    WatchlistService(MarketConfiguration.Watchlist settings, MarketMessages messages, YamlDataFile file,
            DoubleFunction<String> currency) {
        this.settings = settings;
        this.messages = messages;
        this.file = file;
        this.currency = currency;
    }

    public boolean enabled() {
        return settings.enabled();
    }

    public int maxEntries() {
        return settings.maxEntries();
    }

    public void load() {
        if (file == null) {
            return;
        }
        YamlConfiguration yaml = file.load();
        ConfigurationSection w = yaml.getConfigurationSection("watching");
        if (w != null) {
            for (String id : w.getKeys(false)) {
                Set<Material> set = ConcurrentHashMap.newKeySet();
                for (String name : w.getStringList(id)) {
                    Material m = Material.matchMaterial(name);
                    if (m != null) {
                        set.add(m);
                    }
                }
                try {
                    if (!set.isEmpty()) {
                        watched.put(UUID.fromString(id), set);
                    }
                } catch (IllegalArgumentException ignored) {
                    // skip corrupt id
                }
            }
        }
        ConfigurationSection p = yaml.getConfigurationSection("pending");
        if (p != null) {
            for (String id : p.getKeys(false)) {
                List<Pending> list = new ArrayList<>();
                for (String raw : p.getStringList(id)) {
                    Pending parsed = Pending.parse(raw);
                    if (parsed != null) {
                        list.add(parsed);
                    }
                }
                try {
                    if (!list.isEmpty()) {
                        pending.put(UUID.fromString(id), Collections.synchronizedList(list));
                    }
                } catch (IllegalArgumentException ignored) {
                    // skip corrupt id
                }
            }
        }
    }

    public void save() {
        if (file == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        watched.forEach((id, set) -> {
            List<String> names = new ArrayList<>();
            set.forEach(m -> names.add(m.name()));
            Collections.sort(names);
            yaml.set("watching." + id, names);
        });
        pending.forEach((id, list) -> {
            List<String> rows = new ArrayList<>();
            synchronized (list) {
                list.forEach(pd -> rows.add(pd.serialize()));
            }
            if (!rows.isEmpty()) {
                yaml.set("pending." + id, rows);
            }
        });
        file.save(yaml);
    }

    public AddResult add(UUID player, Material material) {
        Set<Material> set = watched.computeIfAbsent(player, id -> ConcurrentHashMap.newKeySet());
        if (set.contains(material)) {
            return AddResult.ALREADY_WATCHING;
        }
        if (set.size() >= settings.maxEntries()) {
            return AddResult.LIMIT_REACHED;
        }
        set.add(material);
        save();
        return AddResult.ADDED;
    }

    public boolean remove(UUID player, Material material) {
        Set<Material> set = watched.get(player);
        boolean removed = set != null && set.remove(material);
        if (removed) {
            if (set.isEmpty()) {
                watched.remove(player);
            }
            save();
        }
        return removed;
    }

    /** Adds the material when absent, removes it when present. Returns {@code true} when now watching. */
    public boolean toggle(UUID player, Material material) {
        if (isWatching(player, material)) {
            remove(player, material);
            return false;
        }
        return add(player, material) == AddResult.ADDED;
    }

    public boolean isWatching(UUID player, Material material) {
        Set<Material> set = watched.get(player);
        return set != null && set.contains(material);
    }

    public List<Material> list(UUID player) {
        Set<Material> set = watched.get(player);
        if (set == null) {
            return List.of();
        }
        List<Material> out = new ArrayList<>(set);
        out.sort(java.util.Comparator.comparing(Material::name));
        return out;
    }

    // ------------------------------------------------------------------ events

    public void onListed(ItemStack item, UUID sellerId, String sellerName, double price) {
        if (!settings.enabled() || !settings.notifyOnListed() || item == null) {
            return;
        }
        dispatch(item, sellerId, new Pending(EventType.LISTED, describe(item), currency.apply(price), sellerName));
    }

    public void onSold(ItemStack item, UUID sellerId, UUID buyerId, String buyerName, double price) {
        if (!settings.enabled() || !settings.notifyOnSold() || item == null) {
            return;
        }
        dispatch(item, sellerId, new Pending(EventType.SOLD, describe(item), currency.apply(price), buyerName), buyerId);
    }

    private void dispatch(ItemStack item, UUID actingPlayer, Pending event, UUID... alsoSkip) {
        Material material = item.getType();
        boolean queued = false;
        for (Map.Entry<UUID, Set<Material>> entry : watched.entrySet()) {
            UUID watcher = entry.getKey();
            if (!entry.getValue().contains(material) || watcher.equals(actingPlayer)) {
                continue;
            }
            boolean skip = false;
            for (UUID other : alsoSkip) {
                if (watcher.equals(other)) {
                    skip = true;
                }
            }
            if (skip) {
                continue;
            }
            Player online = Bukkit.getPlayer(watcher);
            if (online != null && online.isOnline()) {
                online.sendMessage(render(event));
            } else {
                List<Pending> list = pending.computeIfAbsent(watcher, id -> Collections.synchronizedList(new ArrayList<>()));
                synchronized (list) {
                    list.add(event);
                    while (list.size() > settings.maxPendingNotifications()) {
                        list.remove(0);
                    }
                }
                queued = true;
            }
        }
        if (queued) {
            save();
        }
    }

    /** Delivers (and clears) notifications queued while the player was offline. */
    public void deliverPending(Player player) {
        if (!settings.enabled() || player == null) {
            return;
        }
        List<Pending> list = pending.remove(player.getUniqueId());
        if (list == null || list.isEmpty()) {
            return;
        }
        List<Pending> copy;
        synchronized (list) {
            copy = new ArrayList<>(list);
        }
        player.sendMessage(messages.get("watch.login-header", "count", String.valueOf(copy.size())));
        for (Pending event : copy) {
            player.sendMessage(render(event));
        }
        save();
    }

    private String render(Pending event) {
        return messages.get(event.type() == EventType.LISTED ? "watch.notify-listed" : "watch.notify-sold",
                "item", event.item(), "price", event.price(), "player", event.actor());
    }

    static String describe(ItemStack item) {
        if (item == null) {
            return "?";
        }
        int amount = Math.max(1, item.getAmount());
        String name;
        var meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            name = org.bukkit.ChatColor.stripColor(meta.getDisplayName());
        } else {
            name = friendly(item.getType());
        }
        return amount + "x " + name;
    }

    public static String friendly(Material material) {
        String lower = material.name().toLowerCase(java.util.Locale.ENGLISH).replace('_', ' ');
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    /** Unmodifiable snapshot of everybody's watched materials, used by tests. */
    Set<Material> snapshot(UUID player) {
        return new LinkedHashSet<>(list(player));
    }
}
