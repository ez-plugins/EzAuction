package com.skyblockexp.ezauction.config;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Sales tax settings: a base percentage deducted from the seller's payout, optional
 * permission based tiers (lowest matching rate wins) and an exemption permission.
 */
public final class SalesTaxConfiguration {

    /** Permission that exempts a seller from sales tax entirely. */
    public static final String EXEMPT_PERMISSION = "ezauction.tax.exempt";

    /** The sale channel a payout belongs to. */
    public enum Channel { LISTING, ORDER, LIVE }

    private final boolean enabled;
    private final double percent;
    private final boolean applyToListings;
    private final boolean applyToOrders;
    private final boolean applyToLive;
    private final Map<String, Double> tiers;

    public SalesTaxConfiguration(boolean enabled, double percent, boolean applyToListings, boolean applyToOrders,
            boolean applyToLive, Map<String, Double> tiers) {
        this.enabled = enabled;
        this.percent = clamp(percent);
        this.applyToListings = applyToListings;
        this.applyToOrders = applyToOrders;
        this.applyToLive = applyToLive;
        Map<String, Double> sanitized = new HashMap<>();
        if (tiers != null) {
            tiers.forEach((permission, rate) -> {
                if (permission != null && !permission.isBlank() && rate != null) {
                    sanitized.put(permission, clamp(rate));
                }
            });
        }
        this.tiers = Map.copyOf(sanitized);
    }

    private static double clamp(double value) {
        if (!Double.isFinite(value)) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(100.0D, value));
    }

    public boolean enabled() {
        return enabled;
    }

    public double percent() {
        return percent;
    }

    public boolean appliesTo(Channel channel) {
        if (!enabled || channel == null) {
            return false;
        }
        return switch (channel) {
            case LISTING -> applyToListings;
            case ORDER -> applyToOrders;
            case LIVE -> applyToLive;
        };
    }

    /**
     * Resolves the tax percentage for a seller.
     *
     * @param permissionCheck tests whether the seller holds a permission; {@code null} when the
     *                        seller is offline, in which case the base rate applies
     */
    public double rateFor(Channel channel, Predicate<String> permissionCheck) {
        if (!appliesTo(channel)) {
            return 0.0D;
        }
        double rate = percent;
        if (permissionCheck != null) {
            if (permissionCheck.test(EXEMPT_PERMISSION)) {
                return 0.0D;
            }
            for (Map.Entry<String, Double> tier : tiers.entrySet()) {
                if (tier.getValue() < rate && permissionCheck.test(tier.getKey())) {
                    rate = tier.getValue();
                }
            }
        }
        return rate;
    }

    public static SalesTaxConfiguration disabled() {
        return new SalesTaxConfiguration(false, 0.0D, true, true, true, Map.of());
    }

    public static SalesTaxConfiguration from(ConfigurationSection section) {
        if (section == null) {
            return disabled();
        }
        Map<String, Double> tiers = new HashMap<>();
        // Permission nodes contain dots, so tiers are a list of "permission: percent" strings.
        for (String entry : section.getStringList("tiers")) {
            int idx = entry.lastIndexOf(':');
            if (idx > 0) {
                try {
                    tiers.put(entry.substring(0, idx).trim(), Double.parseDouble(entry.substring(idx + 1).trim()));
                } catch (NumberFormatException ignored) {
                    // skip malformed entries
                }
            }
        }
        return new SalesTaxConfiguration(section.getBoolean("enabled", false), section.getDouble("percent", 5.0D),
                section.getBoolean("apply-to.listings", true), section.getBoolean("apply-to.orders", true),
                section.getBoolean("apply-to.live-auctions", true), tiers);
    }
}
