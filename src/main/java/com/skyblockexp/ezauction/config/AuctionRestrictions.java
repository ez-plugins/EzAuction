package com.skyblockexp.ezauction.config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Item blacklist and price limit rules applied when creating listings and buy orders.
 * Immutable; populated from the {@code restrictions} section of {@code auction.yml}.
 */
public final class AuctionRestrictions {

    /** Permission that bypasses the item blacklist. */
    public static final String BYPASS_BLACKLIST_PERMISSION = "ezauction.bypass.blacklist";
    /** Permission that bypasses price limits. */
    public static final String BYPASS_PRICE_LIMITS_PERMISSION = "ezauction.bypass.pricelimits";

    /** The kind of price limit that was violated. */
    public enum PriceViolationType { TOTAL_MAXIMUM, ITEM_MINIMUM, ITEM_MAXIMUM }

    /** A violated price limit, with the limit value that was exceeded. */
    public record PriceViolation(PriceViolationType type, double limit, double perItemPrice) { }

    /** Per-item price range for a single material. A value {@code <= 0} means unbounded. */
    public record PriceRange(double minimum, double maximum) { }

    private final boolean blacklistEnabled;
    private final Set<String> blacklistedMaterials;
    private final List<Pattern> blacklistedPatterns;
    private final List<String> blacklistedNameFragments;
    private final boolean priceLimitsEnabled;
    private final double maximumPrice;
    private final Map<String, PriceRange> itemLimits;

    public AuctionRestrictions(boolean blacklistEnabled, Set<String> materials, List<String> nameFragments,
            boolean priceLimitsEnabled, double maximumPrice, Map<String, PriceRange> itemLimits) {
        this.blacklistEnabled = blacklistEnabled;
        Set<String> exact = new HashSet<>();
        List<Pattern> patterns = new ArrayList<>();
        if (materials != null) {
            for (String entry : materials) {
                if (entry == null || entry.isBlank()) {
                    continue;
                }
                String normalized = entry.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", "");
                if (normalized.contains("*")) {
                    patterns.add(Pattern.compile(Pattern.quote(normalized).replace("*", "\\E.*\\Q")));
                } else {
                    exact.add(normalized);
                }
            }
        }
        this.blacklistedMaterials = Set.copyOf(exact);
        this.blacklistedPatterns = List.copyOf(patterns);
        List<String> fragments = new ArrayList<>();
        if (nameFragments != null) {
            for (String fragment : nameFragments) {
                if (fragment != null && !fragment.isBlank()) {
                    fragments.add(fragment.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        this.blacklistedNameFragments = List.copyOf(fragments);
        this.priceLimitsEnabled = priceLimitsEnabled;
        this.maximumPrice = Double.isFinite(maximumPrice) ? Math.max(0.0D, maximumPrice) : 0.0D;
        Map<String, PriceRange> limits = new HashMap<>();
        if (itemLimits != null) {
            itemLimits.forEach((key, value) -> {
                if (key != null && value != null) {
                    limits.put(key.trim().toUpperCase(Locale.ROOT).replace("MINECRAFT:", ""), value);
                }
            });
        }
        this.itemLimits = Map.copyOf(limits);
    }

    public boolean blacklistEnabled() {
        return blacklistEnabled;
    }

    public boolean priceLimitsEnabled() {
        return priceLimitsEnabled;
    }

    public double maximumPrice() {
        return maximumPrice;
    }

    /** Returns {@code true} when the item may not be listed or requested. */
    public boolean isBlacklisted(ItemStack item) {
        if (!blacklistEnabled || item == null) {
            return false;
        }
        String type = item.getType().name();
        if (blacklistedMaterials.contains(type)) {
            return true;
        }
        for (Pattern pattern : blacklistedPatterns) {
            if (pattern.matcher(type).matches()) {
                return true;
            }
        }
        if (!blacklistedNameFragments.isEmpty() && item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            if (meta != null && meta.hasDisplayName() && meta.displayName() != null) {
                String name = PlainTextComponentSerializer.plainText().serialize(meta.displayName())
                        .toLowerCase(Locale.ROOT);
                for (String fragment : blacklistedNameFragments) {
                    if (name.contains(fragment)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Validates the total price for a stack against the configured limits.
     *
     * @param item       the item (its amount is used to derive the per-item price)
     * @param totalPrice the total price asked for the whole stack
     * @return the violated limit, or empty when the price is acceptable
     */
    public Optional<PriceViolation> checkPrice(ItemStack item, double totalPrice) {
        if (!priceLimitsEnabled || item == null) {
            return Optional.empty();
        }
        int amount = Math.max(1, item.getAmount());
        double perItem = totalPrice / amount;
        if (maximumPrice > 0.0D && totalPrice > maximumPrice) {
            return Optional.of(new PriceViolation(PriceViolationType.TOTAL_MAXIMUM, maximumPrice, perItem));
        }
        PriceRange range = itemLimits.get(item.getType().name());
        if (range != null) {
            if (range.minimum() > 0.0D && perItem < range.minimum()) {
                return Optional.of(new PriceViolation(PriceViolationType.ITEM_MINIMUM, range.minimum(), perItem));
            }
            if (range.maximum() > 0.0D && perItem > range.maximum()) {
                return Optional.of(new PriceViolation(PriceViolationType.ITEM_MAXIMUM, range.maximum(), perItem));
            }
        }
        return Optional.empty();
    }

    public static AuctionRestrictions defaults() {
        return new AuctionRestrictions(true, DefaultBlacklist.MATERIALS, List.of(), false, 0.0D, Map.of());
    }

    public static AuctionRestrictions from(ConfigurationSection section) {
        if (section == null) {
            return defaults();
        }
        ConfigurationSection blacklist = section.getConfigurationSection("blacklist");
        boolean blacklistEnabled = blacklist == null || blacklist.getBoolean("enabled", true);
        Set<String> materials = blacklist != null && blacklist.isList("materials")
                ? new HashSet<>(blacklist.getStringList("materials"))
                : DefaultBlacklist.MATERIALS;
        List<String> names = blacklist != null ? blacklist.getStringList("display-name-contains") : List.of();

        ConfigurationSection limits = section.getConfigurationSection("price-limits");
        boolean limitsEnabled = limits != null && limits.getBoolean("enabled", false);
        double maximum = limits != null ? limits.getDouble("maximum-price", 0.0D) : 0.0D;
        Map<String, PriceRange> itemLimits = new HashMap<>();
        ConfigurationSection items = limits != null ? limits.getConfigurationSection("items") : null;
        if (items != null) {
            for (String key : items.getKeys(false)) {
                ConfigurationSection entry = items.getConfigurationSection(key);
                if (entry != null) {
                    itemLimits.put(key, new PriceRange(entry.getDouble("minimum", 0.0D),
                            entry.getDouble("maximum", 0.0D)));
                }
            }
        }
        return new AuctionRestrictions(blacklistEnabled, materials, names, limitsEnabled, maximum, itemLimits);
    }

    /** Admin-only items that are blocked unless the server overrides the list. */
    private static final class DefaultBlacklist {
        static final Set<String> MATERIALS = Set.of("BEDROCK", "BARRIER", "LIGHT", "COMMAND_BLOCK",
                "CHAIN_COMMAND_BLOCK", "REPEATING_COMMAND_BLOCK", "COMMAND_BLOCK_MINECART", "STRUCTURE_BLOCK",
                "STRUCTURE_VOID", "JIGSAW", "DEBUG_STICK", "KNOWLEDGE_BOOK", "SPAWNER", "REINFORCED_DEEPSLATE");

        private DefaultBlacklist() { }
    }
}
