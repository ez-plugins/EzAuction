package com.skyblockexp.ezauction.service;

import com.skyblockexp.ezauction.EzAuctionPlugin;
import com.skyblockexp.ezauction.bootstrap.PluginRegistry;
import com.skyblockexp.ezauction.config.AuctionBackendMessages;
import com.skyblockexp.ezauction.config.AuctionConfiguration;
import com.skyblockexp.ezauction.config.AuctionRestrictions;
import com.skyblockexp.ezauction.model.AuctionOperationResult;
import com.skyblockexp.ezauction.transaction.AuctionTransactionService;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Applies the item blacklist and price limits from {@link AuctionRestrictions} to listing and
 * buy order creation. Players holding the bypass permissions are never restricted.
 */
final class AuctionRestrictionValidator {

    private final AuctionConfiguration configuration;
    private final AuctionTransactionService transactionService;

    AuctionRestrictionValidator(AuctionConfiguration configuration, AuctionTransactionService transactionService) {
        this.configuration = configuration;
        this.transactionService = transactionService;
    }

    /**
     * Validates an item and total price.
     *
     * @return a failure result when a rule is violated, or empty when the request is allowed
     */
    Optional<AuctionOperationResult> validate(Player player, ItemStack item, double totalPrice) {
        AuctionConfiguration current = current();
        if (current == null || item == null) {
            return Optional.empty();
        }
        AuctionRestrictions restrictions = current.restrictions();
        AuctionBackendMessages.RestrictionMessages messages = current.backendMessages().restrictions();

        if (restrictions.isBlacklisted(item)
                && (player == null || !player.hasPermission(AuctionRestrictions.BYPASS_BLACKLIST_PERMISSION))) {
            return Optional.of(AuctionOperationResult.failure(
                    format(messages.blacklisted(), "item", describe(item))));
        }
        if (player != null && player.hasPermission(AuctionRestrictions.BYPASS_PRICE_LIMITS_PERMISSION)) {
            return Optional.empty();
        }
        return restrictions.checkPrice(item, totalPrice).map(violation -> {
            String template = switch (violation.type()) {
                case TOTAL_MAXIMUM -> messages.priceMaximum();
                case ITEM_MINIMUM -> messages.itemPriceMinimum();
                case ITEM_MAXIMUM -> messages.itemPriceMaximum();
            };
            String limit = money(violation.limit());
            return AuctionOperationResult.failure(format(template, "item", describe(item),
                    "minimum", limit, "maximum", limit, "price", money(violation.perItemPrice())));
        });
    }

    /** Prefers the registry's configuration so {@code /auction reload} takes effect immediately. */
    private AuctionConfiguration current() {
        PluginRegistry registry = EzAuctionPlugin.getStaticRegistry();
        AuctionConfiguration live = registry != null ? registry.getConfiguration() : null;
        return live != null ? live : configuration;
    }

    private String money(double amount) {
        return transactionService != null ? transactionService.formatCurrency(amount) : String.valueOf(amount);
    }

    private static String describe(ItemStack item) {
        String[] words = item.getType().name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder builder = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return builder.toString();
    }

    private static String format(String template, String... replacements) {
        String formatted = template;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            formatted = formatted.replace("{" + replacements[i] + "}", replacements[i + 1]);
        }
        return ChatColor.translateAlternateColorCodes('&', formatted);
    }
}
