package com.skyblockexp.ezauction.transaction;

import com.skyblockexp.ezauction.model.AuctionOperationResult;

import com.skyblockexp.ezauction.config.AuctionBackendMessages;
import com.skyblockexp.ezauction.config.SalesTaxConfiguration;
import com.skyblockexp.ezauction.util.EconomyUtils;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.UUID;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Handles money movement for auction listings.
 */
public class AuctionTransactionService {

    private static final NumberFormat CURRENCY_FORMAT = NumberFormat.getCurrencyInstance(Locale.US);

    private final JavaPlugin plugin;
    private final Economy economy;
    private final AuctionBackendMessages.EconomyMessages messages;
    private final AuctionBackendMessages.FallbackMessages fallbackMessages;
    /** Optional currency display template - e.g. {@code "{amount} coins"}. Null/empty = use Vault/default. */
    private volatile String currencyTemplate = null;
    /** Optional number format for the {@code {amount}} placeholder inside the template. */
    private volatile java.text.DecimalFormat decimalFormat = null;
    private volatile SalesTaxConfiguration salesTax = SalesTaxConfiguration.disabled();
    private volatile AuctionBackendMessages.RestrictionMessages restrictionMessages =
            AuctionBackendMessages.RestrictionMessages.defaults();

    public AuctionTransactionService(JavaPlugin plugin, Economy economy,
            AuctionBackendMessages.EconomyMessages messages,
            AuctionBackendMessages.FallbackMessages fallbackMessages) {
        this.plugin = plugin;
        this.economy = economy;
        this.messages = messages != null ? messages : AuctionBackendMessages.EconomyMessages.defaults();
        this.fallbackMessages = fallbackMessages != null
                ? fallbackMessages
                : AuctionBackendMessages.FallbackMessages.defaults();
    }

    /** Result of a sales tax calculation: the applied rate (percent) and the amount withheld. */
    public record TaxQuote(double percent, double tax) {
        public static final TaxQuote NONE = new TaxQuote(0.0D, 0.0D);
    }

    /** Configures the sales tax applied to seller payouts. {@code null} disables it. */
    public void setSalesTax(SalesTaxConfiguration salesTax, AuctionBackendMessages.RestrictionMessages taxMessages) {
        this.salesTax = salesTax != null ? salesTax : SalesTaxConfiguration.disabled();
        if (taxMessages != null) {
            this.restrictionMessages = taxMessages;
        }
    }

    /**
     * Calculates the tax withheld from a seller's gross payout. Tier and exemption permissions
     * are only evaluated for online sellers; offline sellers pay the base rate.
     */
    public TaxQuote quoteSalesTax(UUID sellerId, double grossAmount, SalesTaxConfiguration.Channel channel) {
        double gross = EconomyUtils.normalizeCurrency(grossAmount);
        if (gross <= 0 || !salesTax.appliesTo(channel)) {
            return TaxQuote.NONE;
        }
        Player online = sellerId != null ? plugin.getServer().getPlayer(sellerId) : null;
        double percent = salesTax.rateFor(channel, online != null ? online::hasPermission : null);
        if (percent <= 0.0D) {
            return TaxQuote.NONE;
        }
        double tax = Math.min(gross, EconomyUtils.normalizeCurrency(gross * percent / 100.0D));
        return new TaxQuote(percent, tax);
    }

    /** Tells an online seller how much tax was withheld from a payout. */
    public void notifyTaxDeducted(UUID sellerId, double grossAmount, TaxQuote quote) {
        if (quote == null || quote.tax() <= 0.0D || sellerId == null) {
            return;
        }
        Player seller = plugin.getServer().getPlayer(sellerId);
        if (seller == null) {
            return;
        }
        seller.sendMessage(formatMessage(restrictionMessages.taxDeducted(),
                "tax", formatCurrency(quote.tax()),
                "percent", trimPercent(quote.percent()),
                "net", formatCurrency(Math.max(0.0D, grossAmount - quote.tax()))));
    }

    private static String trimPercent(double percent) {
        return percent == Math.rint(percent) ? String.valueOf((long) percent) : String.valueOf(percent);
    }

    public AuctionOperationResult chargeListingDeposit(Player seller, double deposit) {
        double normalized = EconomyUtils.normalizeCurrency(deposit);
        if (normalized <= 0 || economy == null) {
            if (economy == null && normalized > 0) {
                return AuctionOperationResult.failure(formatMessage(messages.noProvider()));
            }
            return AuctionOperationResult.success("");
        }

        if (economy.getBalance(seller) < normalized) {
            return AuctionOperationResult.failure(formatMessage(messages.depositInsufficient(),
                    "amount", formatCurrency(normalized)));
        }

        EconomyResponse response = economy.withdrawPlayer(seller, normalized);
        if (!response.transactionSuccess()) {
            return AuctionOperationResult.failure(formatMessage(messages.transactionFailed(),
                    "error", normalizeError(response.errorMessage)));
        }

        return AuctionOperationResult.success("");
    }

    public AuctionOperationResult withdrawBuyer(Player buyer, double amount) {
        double normalized = EconomyUtils.normalizeCurrency(amount);
        if (normalized <= 0) {
            return AuctionOperationResult.failure(formatMessage(messages.invalidPrice()));
        }

        if (economy == null) {
            return AuctionOperationResult.failure(formatMessage(messages.noProvider()));
        }

        if (economy.getBalance(buyer) < normalized) {
            return AuctionOperationResult.failure(formatMessage(messages.purchaseInsufficient()));
        }

        EconomyResponse response = economy.withdrawPlayer(buyer, normalized);
        if (!response.transactionSuccess()) {
            return AuctionOperationResult.failure(formatMessage(messages.transactionFailed(),
                    "error", normalizeError(response.errorMessage)));
        }

        return AuctionOperationResult.success("");
    }

    public AuctionOperationResult creditSeller(UUID sellerId, double amount) {
        double normalized = EconomyUtils.normalizeCurrency(amount);
        if (normalized <= 0) {
            return AuctionOperationResult.success("");
        }

        if (economy == null) {
            return AuctionOperationResult.failure(formatMessage(messages.noProvider()));
        }

        OfflinePlayer seller = plugin.getServer().getOfflinePlayer(sellerId);
        EconomyResponse response = economy.depositPlayer(seller, normalized);
        if (!response.transactionSuccess()) {
            return AuctionOperationResult.failure(formatMessage(messages.transactionFailed(),
                    "error", normalizeError(response.errorMessage)));
        }

        return AuctionOperationResult.success("");
    }

    public AuctionOperationResult reserveOrderFunds(Player buyer, double amount) {
        double normalized = EconomyUtils.normalizeCurrency(amount);
        if (normalized <= 0.0D) {
            return AuctionOperationResult.failure(formatMessage(messages.reservePositive()));
        }

        if (economy == null) {
            return AuctionOperationResult.failure(formatMessage(messages.noProvider()));
        }

        if (economy.getBalance(buyer) < normalized) {
            return AuctionOperationResult.failure(formatMessage(messages.reserveInsufficient()));
        }

        EconomyResponse response = economy.withdrawPlayer(buyer, normalized);
        if (!response.transactionSuccess()) {
            return AuctionOperationResult.failure(formatMessage(messages.transactionFailed(),
                    "error", normalizeError(response.errorMessage)));
        }

        return AuctionOperationResult.success("");
    }

    public void refundOrderBuyer(UUID buyerId, double amount) {
        double normalized = EconomyUtils.normalizeCurrency(amount);
        if (economy == null || normalized <= 0.0D || buyerId == null) {
            return;
        }

        OfflinePlayer buyer = plugin.getServer().getOfflinePlayer(buyerId);
        EconomyResponse response = economy.depositPlayer(buyer, normalized);
        if (!response.transactionSuccess()) {
            plugin.getLogger().warning("Failed to refund buy order funds: " + response.errorMessage);
        }
    }

    public AuctionOperationResult payOrderSeller(UUID sellerId, double amount) {
        double normalized = EconomyUtils.normalizeCurrency(amount);
        if (normalized <= 0.0D) {
            return AuctionOperationResult.success("");
        }

        if (economy == null) {
            return AuctionOperationResult.failure(formatMessage(messages.noProvider()));
        }

        OfflinePlayer seller = plugin.getServer().getOfflinePlayer(sellerId);
        EconomyResponse response = economy.depositPlayer(seller, normalized);
        if (!response.transactionSuccess()) {
            return AuctionOperationResult.failure(formatMessage(messages.transactionFailed(),
                    "error", normalizeError(response.errorMessage)));
        }

        return AuctionOperationResult.success("");
    }

    public void refundBuyer(Player buyer, double amount) {
        double normalized = EconomyUtils.normalizeCurrency(amount);
        if (economy == null || normalized <= 0) {
            return;
        }

        EconomyResponse response = economy.depositPlayer(buyer, normalized);
        if (!response.transactionSuccess()) {
            plugin.getLogger().warning(
                    "Failed to refund buyer after unsuccessful auction purchase: " + response.errorMessage);
        }
    }

    public void refundListingDeposit(UUID sellerId, double deposit) {
        double normalized = EconomyUtils.normalizeCurrency(deposit);
        if (economy == null || normalized <= 0) {
            return;
        }

        OfflinePlayer seller = plugin.getServer().getOfflinePlayer(sellerId);
        EconomyResponse response = economy.depositPlayer(seller, normalized);
        if (!response.transactionSuccess()) {
            plugin.getLogger().warning(
                    "Failed to refund auction listing deposit: " + response.errorMessage);
        }
    }

    /**
     * Configures an optional currency display override. When set, the {@code template} is used
     * instead of Vault's {@code economy.format()} - replace {@code {amount}} with the formatted number.
     *
     * @param template      e.g. {@code "{amount} coins"} or {@code "$&a{amount}"}. Null/blank = disable override.
     * @param numberPattern {@link java.text.DecimalFormat} pattern for {@code {amount}}, e.g. {@code "#,##0.00"}.
     */
    public void setCurrencyFormat(String template, String numberPattern) {
        this.currencyTemplate = (template != null && !template.isBlank()) ? template : null;
        if (numberPattern != null && !numberPattern.isBlank()) {
            try {
                this.decimalFormat = new java.text.DecimalFormat(numberPattern);
            } catch (IllegalArgumentException ignored) {
                this.decimalFormat = null;
            }
        } else {
            this.decimalFormat = null;
        }
    }

    public String formatCurrency(double amount) {
        double normalized = EconomyUtils.normalizeCurrency(amount);
        // If a custom currency template is configured, use it instead of Vault/default
        String template = this.currencyTemplate;
        if (template != null) {
            String formattedNumber;
            java.text.DecimalFormat fmt = this.decimalFormat;
            if (fmt != null) {
                synchronized (fmt) {
                    formattedNumber = fmt.format(normalized);
                }
            } else {
                formattedNumber = String.format(Locale.US, "%.2f", normalized);
            }
            return template.replace("{amount}", formattedNumber);
        }
        if (economy != null) {
            return economy.format(normalized);
        }
        synchronized (CURRENCY_FORMAT) {
            return CURRENCY_FORMAT.format(normalized);
        }
    }

    private String formatMessage(String template, String... replacements) {
        if (template == null || template.isEmpty()) {
            return "";
        }
        String formatted = template;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            String key = replacements[i];
            String value = replacements[i + 1];
            formatted = formatted.replace("{" + key + "}", value != null ? value : "");
        }
        return colorize(formatted);
    }

    private String colorize(String message) {
        if (message == null || message.isEmpty()) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    private String normalizeError(String error) {
        if (error == null || error.isBlank()) {
            return fallbackMessages.unknownError();
        }
        return error;
    }
}
