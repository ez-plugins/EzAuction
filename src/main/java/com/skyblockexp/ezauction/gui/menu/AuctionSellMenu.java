package com.skyblockexp.ezauction.gui.menu;
import com.skyblockexp.ezauction.compat.Scheduler;
import com.skyblockexp.ezauction.gui.state.SellMenuState;
import com.skyblockexp.ezauction.gui.holder.SellMenuHolder;

import com.skyblockexp.ezauction.service.AuctionManager;
import com.skyblockexp.ezauction.model.AuctionOperationResult;
import com.skyblockexp.ezauction.transaction.AuctionTransactionService;
import com.skyblockexp.ezauction.compat.ItemTagStorage;
import com.skyblockexp.ezauction.config.AuctionListingRules;
import com.skyblockexp.ezauction.config.AuctionMenuInteractionConfiguration;
import com.skyblockexp.ezauction.config.AuctionMessageConfiguration;
import com.skyblockexp.ezauction.config.AuctionMessageConfiguration.SellMessages;
import com.skyblockexp.ezauction.util.EconomyUtils;
import com.skyblockexp.ezauction.util.ItemValueProvider;
import com.skyblockexp.ezauction.gui.holder.SellMenuHolder.Target;
import com.skyblockexp.ezauction.live.LiveAuctionManager;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Presents an interactive interface for creating auction listings.
 * Event handling is delegated via AuctionSellMenuListener.
 */
public class AuctionSellMenu {

    private static final String ACTION_PRICE_ADJUST = "price_adjust";
    private static final String ACTION_PRICE_CUSTOM = "price_custom";
    private static final String ACTION_DURATION_NEXT = "duration_next";
    private static final String ACTION_CONFIRM = "confirm";
    private static final String ACTION_CANCEL = "cancel";
    private static final String ACTION_AMOUNT_ADJUST = "amount_adjust";

    private final JavaPlugin plugin;
    private final AuctionManager auctionManager;
    private final AuctionTransactionService transactionService;
    private final AuctionListingRules listingRules;
    private final ItemValueProvider itemValueProvider;

    private final String actionKey;
    private final String priceAdjustKey;
    private final String amountAdjustKey;
    private final ItemTagStorage itemTagStorage;

    private final AuctionMenuInteractionConfiguration.SellMenuLayoutConfiguration layout;
    private final ItemStack fillerPane;

    private final ConcurrentMap<UUID, SellMenuState> pendingPriceInputs;
    private final ConcurrentMap<UUID, Target> pendingTargets = new ConcurrentHashMap<>();

    private final Duration[] durationOptions;
    private final int defaultDurationIndex;
    private final double minimumPrice;
    private final Duration longestDurationOption;
    private final double defaultPrice;
    private final double[] priceAdjustments;
    private final int[] amountAdjustments;
    private final SellMessages messages;
    private LiveAuctionManager liveAuctionManager; 

    public AuctionSellMenu(JavaPlugin plugin, AuctionManager auctionManager,
                           AuctionTransactionService transactionService, AuctionListingRules listingRules,
                           List<Duration> configuredDurationOptions,
                           AuctionMenuInteractionConfiguration.SellMenuInteractionConfiguration sellConfiguration,
                           ItemValueProvider itemValueProvider, SellMessages messages, ItemTagStorage itemTagStorage) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.auctionManager = Objects.requireNonNull(auctionManager, "auctionManager");
        this.transactionService = Objects.requireNonNull(transactionService, "transactionService");
        this.listingRules = Objects.requireNonNull(listingRules, "listingRules");
        this.itemValueProvider = itemValueProvider != null ? itemValueProvider : ItemValueProvider.none();
        this.messages = messages != null ? messages : SellMessages.defaults();
        this.actionKey = "auction_sell_action";
        this.priceAdjustKey = "auction_sell_adjust";
        this.amountAdjustKey = "auction_sell_amount";
        this.itemTagStorage = Objects.requireNonNull(itemTagStorage, "itemTagStorage");
        this.pendingPriceInputs = new ConcurrentHashMap<>();
        this.durationOptions = buildDurationOptions(listingRules, configuredDurationOptions);
        this.defaultDurationIndex = resolveDefaultDurationIndex(durationOptions, listingRules.defaultDuration());
        this.minimumPrice = Math.max(0.0D, listingRules.minimumPrice());
        this.longestDurationOption = resolveLongestDuration(durationOptions, listingRules);
        AuctionMenuInteractionConfiguration.SellMenuInteractionConfiguration interactions = sellConfiguration != null
                ? sellConfiguration
                : AuctionMenuInteractionConfiguration.defaults().sellMenu();
        this.layout = interactions.layout();
        this.fillerPane = createBaseItem(layout.filler());
        this.defaultPrice = Math.max(0.0D, interactions.defaultPrice());
        List<Double> adjustments = interactions.priceAdjustments();
        this.priceAdjustments = new double[adjustments.size()];
        for (int i = 0; i < adjustments.size(); i++) {
            Double value = adjustments.get(i);
            this.priceAdjustments[i] = value != null ? value.doubleValue() : 0.0D;
        }
        List<Integer> qtyAdjustments = interactions.quantityAdjustments();
        this.amountAdjustments = new int[qtyAdjustments.size()];
        for (int i = 0; i < qtyAdjustments.size(); i++) {
            Integer value = qtyAdjustments.get(i);
            this.amountAdjustments[i] = value != null ? value.intValue() : 0;
        }
        this.liveAuctionManager = null;
    }

    public AuctionSellMenu(JavaPlugin plugin,
                           AuctionManager auctionManager,
                           LiveAuctionManager liveAuctionManager,
                           AuctionTransactionService transactionService,
                           AuctionListingRules listingRules,
                           List<Duration> configuredDurationOptions,
                           AuctionMenuInteractionConfiguration.SellMenuInteractionConfiguration sellConfiguration,
                           ItemValueProvider itemValueProvider,
                           AuctionMessageConfiguration.SellMessages messages,
                           ItemTagStorage itemTagStorage) {
        this(plugin, auctionManager, transactionService, listingRules,
             configuredDurationOptions, sellConfiguration, itemValueProvider, messages, itemTagStorage);
        this.liveAuctionManager = liveAuctionManager;
    }

    /** Opens the sell menu for the item in the player's main hand. */
    public void openSellMenu(Player player, Target target) {
        if (player == null) return;

        ItemStack item = player.getInventory().getItemInMainHand();
        if (item == null || item.getType() == Material.AIR) {
            sendMessage(player, messages.itemRequired());
            return;
        }

        double startingPrice = Math.max(minimumPrice, defaultPrice);
        Double recommendedPrice = null;

        OptionalDouble estimate = itemValueProvider.estimate(item);
        if (estimate.isPresent() && estimate.getAsDouble() > 0.0D) {
            double normalized = EconomyUtils.normalizeCurrency(Math.max(minimumPrice, estimate.getAsDouble()));
            if (normalized > 0.0D) {
                recommendedPrice = normalized;
                startingPrice = normalized;
            }
        }

        SellMenuState state = new SellMenuState(
                item.clone(),
                startingPrice,
                defaultDurationIndex,
                recommendedPrice,
                durationOptions,
                listingRules
        );

        openSellMenu(player, state, target);
    }

    /**
     * Opens the sell menu for the team auction target.
     */
    public void openTeamSell(Player player) {
        openSellMenu(player, SellMenuHolder.Target.TEAM);
    }

    /**
     * Opens the sell menu for the live auction target.
     * Used by the /liveauction sell command.
     */
    public void openLive(Player player) {
        openSellMenu(player, SellMenuHolder.Target.LIVE);
    }

    /**
     * Opens the sell menu for the live auction target with optional prefilled stack size and price.
     * Pass {@code -1} for either parameter to use the defaults.
     *
     * @param player      the player opening the menu
     * @param prefillSize stack size to prefill (-1 = use item amount)
     * @param prefillPrice starting price to prefill (-1 = use default/recommended price)
     */
    public void openLive(Player player, int prefillSize, double prefillPrice) {
        if (player == null) return;
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item == null || item.getType() == Material.AIR) {
            sendMessage(player, messages.itemRequired());
            return;
        }

        double startingPrice = Math.max(minimumPrice, defaultPrice);
        Double recommendedPrice = null;

        OptionalDouble estimate = itemValueProvider.estimate(item);
        if (estimate.isPresent() && estimate.getAsDouble() > 0.0D) {
            double normalized = EconomyUtils.normalizeCurrency(Math.max(minimumPrice, estimate.getAsDouble()));
            if (normalized > 0.0D) {
                recommendedPrice = normalized;
                startingPrice = normalized;
            }
        }

        // Apply prefill overrides
        if (prefillPrice > 0.0D) {
            startingPrice = Math.max(minimumPrice, EconomyUtils.normalizeCurrency(prefillPrice));
        }

        SellMenuState state = new SellMenuState(
                item.clone(),
                startingPrice,
                defaultDurationIndex,
                recommendedPrice,
                durationOptions,
                listingRules
        );

        if (prefillSize > 0) {
            int maxAmount = item.getAmount();
            int clamped = Math.max(1, Math.min(maxAmount, prefillSize));
            // Adjust from 1 (default) to desired size
            int delta = clamped - state.quantity();
            if (delta != 0) state.adjustQuantity(delta);
        }

        openSellMenu(player, state, SellMenuHolder.Target.LIVE);
    }

    private void openSellMenu(Player player, SellMenuState state, Target target) {
        if (player == null || state == null) return;

        SellMenuHolder holder = new SellMenuHolder(player.getUniqueId(), state);
        holder.setTarget(target);


        Inventory inventory = Bukkit.createInventory(holder, layout.size(), colorize(layout.title()));
        holder.setInventory(inventory);
        refreshMenu(holder);
        player.openInventory(inventory);
    }

    private void refreshMenu(SellMenuHolder holder) {
        Inventory inventory = holder.getInventory();
        if (inventory == null) return;

        inventory.clear();
        applyFiller(inventory);

        placePriceAdjustmentButtons(inventory);
        placeAmountAdjustmentButtons(inventory);

        ItemStack listingItem = holder.state().item();
        ItemMeta meta = listingItem.getItemMeta();
        List<String> lore = new ArrayList<>();
        lore.add(ChatColor.GRAY + "Amount: " + ChatColor.AQUA + holder.state().quantity());
        lore.add(ChatColor.GRAY + "Listing Price: " + ChatColor.GOLD + formatPrice(holder.state().price()));
        Double recommended = holder.state().recommendedPrice();
        if (recommended != null) {
            lore.add(ChatColor.GRAY + "Recommended Price: " + ChatColor.GOLD + formatPrice(recommended));
        }
        lore.add(ChatColor.GRAY + "Duration: " + ChatColor.YELLOW + formatDuration(holder.state().duration()));
        lore.add(" ");
        lore.add(ChatColor.YELLOW + "Confirm below to create the listing.");
        if (meta != null) {
            List<String> existingLore = meta.hasLore() ? meta.getLore() : List.of();
            List<String> combined = new ArrayList<>(existingLore);
            if (!combined.isEmpty()) combined.add(" ");
            combined.addAll(lore);
            meta.setLore(combined);
            listingItem.setItemMeta(meta);
        }
        inventory.setItem(layout.listingSlot(), listingItem);

        ItemStack priceDisplay = createPriceDisplay(holder);
        inventory.setItem(layout.priceDisplay().slot(), priceDisplay);

        ItemStack quantityDisplay = createQuantityDisplay(holder);
        inventory.setItem(layout.quantityDisplay().slot(), quantityDisplay);

        ItemStack durationDisplay = createDurationDisplay(holder);
        setPersistent(durationDisplay, actionKey, ACTION_DURATION_NEXT);
        inventory.setItem(layout.durationDisplay().slot(), durationDisplay);

        ItemStack customPrice = createCustomPriceButton();
        setPersistent(customPrice, actionKey, ACTION_PRICE_CUSTOM);
        inventory.setItem(layout.customPrice().slot(), customPrice);

        ItemStack confirm = createConfirmButton(holder);
        setPersistent(confirm, actionKey, ACTION_CONFIRM);
        inventory.setItem(layout.confirmButton().slot(), confirm);

        ItemStack cancel = createCancelButton();
        setPersistent(cancel, actionKey, ACTION_CANCEL);
        inventory.setItem(layout.cancelButton().slot(), cancel);
    }

    private void placePriceAdjustmentButtons(Inventory inventory) {
        double[] adjustments = priceAdjustments;
        int[] slots = layout.priceAdjustmentSlots();
        for (int i = 0; i < adjustments.length && i < slots.length; i++) {
            double amount = adjustments[i];
            if (amount == 0.0D) continue;
            ItemStack button = createPriceAdjustButton(amount);
            setPersistent(button, actionKey, ACTION_PRICE_ADJUST);
            setPersistent(button, priceAdjustKey, amount);
            inventory.setItem(slots[i], button);
        }
    }

    private void placeAmountAdjustmentButtons(Inventory inventory) {
        int[] adjustments = amountAdjustments;
        int[] slots = layout.quantityAdjustmentSlots();
        for (int i = 0; i < adjustments.length && i < slots.length; i++) {
            int amount = adjustments[i];
            if (amount == 0) continue;
            ItemStack button = createAmountAdjustButton(amount);
            setPersistent(button, actionKey, ACTION_AMOUNT_ADJUST);
            setPersistent(button, amountAdjustKey, (double) amount);
            inventory.setItem(slots[i], button);
        }
    }

    private ItemStack createBaseItem(AuctionMenuInteractionConfiguration.MenuButtonDefinition definition) {
        Material material = Material.GRAY_STAINED_GLASS_PANE;
        String displayName = null;
        if (definition != null) {
            Material configured = definition.material();
            if (configured != null) {
                material = configured;
            }
            displayName = definition.displayName();
        }
        ItemStack item = material != null ? new ItemStack(material) : null;
        if (item == null) {
            item = new ItemStack(Material.STONE);
        }
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (displayName != null && !displayName.isEmpty()) {
                meta.setDisplayName(colorize(displayName));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private com.skyblockexp.ezauction.market.MarketService market;

    /** Shows recent sale prices (price history) next to the price controls. */
    public void setMarket(com.skyblockexp.ezauction.market.MarketService market) {
        this.market = market;
    }

    private ItemStack createPriceDisplay(SellMenuHolder holder) {
        AuctionMenuInteractionConfiguration.ButtonLayoutConfiguration definition = layout.priceDisplay();
        ItemStack item = createBaseItem(definition.button());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String displayName = definition.button().displayName();
            if (displayName != null && !displayName.isEmpty()) {
                meta.setDisplayName(colorize(displayName));
            }
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Current Price: " + ChatColor.GOLD + formatPrice(holder.state().price()));
            Double recommended = holder.state().recommendedPrice();
            if (recommended != null) {
                lore.add(ChatColor.GRAY + "Recommended Price: " + ChatColor.GOLD + formatPrice(recommended));
            }
            lore.add(ChatColor.GRAY + "Use the buttons above to adjust.");
            if (market != null) {
                lore.addAll(market.sellPriceLore(holder.state().item(), holder.state().quantity()));
            }
            if (minimumPrice > 0.0D) {
                lore.add(ChatColor.GRAY + "Minimum Price: " + ChatColor.GOLD + formatPrice(minimumPrice));
            }
            double depositPercent = listingRules.depositPercent();
            if (depositPercent > 0.0D) {
                lore.add(ChatColor.GRAY + "Deposit: " + ChatColor.GOLD
                        + String.format(Locale.ENGLISH, "%.1f%%", depositPercent));
            }
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack createDurationDisplay(SellMenuHolder holder) {
        AuctionMenuInteractionConfiguration.ButtonLayoutConfiguration definition = layout.durationDisplay();
        ItemStack item = createBaseItem(definition.button());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String displayName = definition.button().displayName();
            if (displayName != null && !displayName.isEmpty()) {
                meta.setDisplayName(colorize(displayName));
            }
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Current Duration: " + ChatColor.YELLOW + formatDuration(holder.state().duration()));
            lore.add(ChatColor.GRAY + "Click to cycle through available durations.");
            lore.add(ChatColor.GRAY + "Longest Option: " + ChatColor.YELLOW + formatDuration(longestDurationOption));
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack createCustomPriceButton() {
        AuctionMenuInteractionConfiguration.ButtonLayoutConfiguration definition = layout.customPrice();
        ItemStack item = createBaseItem(definition.button());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String displayName = definition.button().displayName();
            if (displayName != null && !displayName.isEmpty()) {
                meta.setDisplayName(colorize(displayName));
            }
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Enter a custom price in chat.");
            lore.add(ChatColor.DARK_GRAY + "Type 'cancel' to abort.");
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack createConfirmButton(SellMenuHolder holder) {
        AuctionMenuInteractionConfiguration.ButtonLayoutConfiguration definition = layout.confirmButton();
        ItemStack item = createBaseItem(definition.button());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String displayName = definition.button().displayName();
            if (displayName != null && !displayName.isEmpty()) {
                meta.setDisplayName(colorize(displayName));
            }
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Item: " + ChatColor.AQUA + describeItem(holder.state().item()));
            lore.add(ChatColor.GRAY + "Amount: " + ChatColor.AQUA + holder.state().quantity());
            lore.add(ChatColor.GRAY + "Price: " + ChatColor.GOLD + formatPrice(holder.state().price()));
            Double recommended = holder.state().recommendedPrice();
            if (recommended != null) {
                lore.add(ChatColor.GRAY + "Recommended Price: " + ChatColor.GOLD + formatPrice(recommended));
                double percentOfRecommended = (holder.state().price() / recommended) * 100;
                if (percentOfRecommended < 50) {
                    lore.add(ChatColor.RED + "⚠ Warning: Price is " + String.format(Locale.ENGLISH, "%.0f%%", percentOfRecommended) + " of recommended!");
                    lore.add(ChatColor.RED + "This may be significantly underpriced.");
                }
            }
            lore.add(ChatColor.GRAY + "Duration: " + ChatColor.YELLOW + formatDuration(holder.state().duration()));
            double depositAmount = EconomyUtils.normalizeCurrency(listingRules.depositAmount(holder.state().price()));
            if (depositAmount > 0.0D) {
                lore.add(ChatColor.GRAY + "Listing Fee: " + ChatColor.GOLD + formatPrice(depositAmount)
                        + ChatColor.GRAY + " (" + String.format(Locale.ENGLISH, "%.1f%%", listingRules.depositPercent()) + ")");
            }
            lore.add(" ");
            lore.add(ChatColor.GREEN + "Click to list this item on the auction house.");
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack createCancelButton() {
        AuctionMenuInteractionConfiguration.ButtonLayoutConfiguration definition = layout.cancelButton();
        ItemStack item = createBaseItem(definition.button());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String displayName = definition.button().displayName();
            if (displayName != null && !displayName.isEmpty()) {
                meta.setDisplayName(colorize(displayName));
            }
            meta.setLore(List.of(ChatColor.GRAY + "Return to the auction browser."));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack createPriceAdjustButton(double amount) {
        boolean positive = amount > 0;
        double displayAmount = Math.abs(amount);
        Material material = positive ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE;
        String prefix = positive ? ChatColor.GREEN + "+" : ChatColor.RED + "-";
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(prefix + formatPrice(displayAmount));
            meta.setLore(List.of(ChatColor.GRAY + "Adjust the price by this amount."));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack createAmountAdjustButton(int amount) {
        boolean positive = amount > 0;
        Material material = positive ? Material.CYAN_STAINED_GLASS_PANE : Material.BLUE_STAINED_GLASS_PANE;
        String prefix = positive ? ChatColor.AQUA + "+" : ChatColor.DARK_AQUA + "-";
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(prefix + Math.abs(amount));
            meta.setLore(List.of(ChatColor.GRAY + "Adjust the listing amount by this value."));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack createQuantityDisplay(SellMenuHolder holder) {
        AuctionMenuInteractionConfiguration.ButtonLayoutConfiguration definition = layout.quantityDisplay();
        ItemStack item = createBaseItem(definition.button());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            String displayName = definition.button().displayName();
            if (displayName != null && !displayName.isEmpty()) {
                meta.setDisplayName(colorize(displayName));
            }
            List<String> lore = new ArrayList<>();
            lore.add(ChatColor.GRAY + "Amount: " + ChatColor.AQUA + holder.state().quantity());
            lore.add(ChatColor.GRAY + "Stack Size: " + ChatColor.AQUA + holder.state().item().getAmount());
            lore.add(ChatColor.GRAY + "Use the buttons around to adjust.");
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private void applyFiller(Inventory inventory) {
        if (fillerPane == null) return;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack current = inventory.getItem(slot);
            if (current == null || current.getType() == Material.AIR) {
                inventory.setItem(slot, fillerPane.clone());
            }
        }
    }

    private String colorize(String input) {
        if (input == null) return "";
        return ChatColor.translateAlternateColorCodes('&', input);
    }

    private void sendMessage(Player player, String message) {
        if (player == null || message == null || message.isEmpty()) return;
        player.sendMessage(colorize(message));
    }

    private void setPersistent(ItemStack item, String key, String value) {
        if (item == null || key == null || value == null) {
            return;
        }
        itemTagStorage.setString(item, key, value);
    }

    private void setPersistent(ItemStack item, String key, double value) {
        if (item == null || key == null) {
            return;
        }
        itemTagStorage.setDouble(item, key, value);
    }

    private String formatPrice(double price) {
        return transactionService.formatCurrency(price);
    }

    private String formatDuration(Duration duration) {
        return com.skyblockexp.ezauction.util.DateUtil.formatDuration(duration);
    }

    private String describeItem(ItemStack item) {
        if (item == null) return "Unknown";
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName()) return ChatColor.stripColor(meta.getDisplayName());
        return formatMaterialName(item.getType());
    }

    private String formatMaterialName(Material material) {
        if (material == null) return "Unknown";
        String[] parts = material.name().toLowerCase(Locale.ENGLISH).split("_");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(' ');
        }
        if (builder.length() > 0) builder.setLength(builder.length() - 1);
        return builder.toString();
    }

    /* =========================
       Event handler delegates
       ========================= */

    public void handleInventoryDrag(InventoryDragEvent event) {
        Inventory topInventory = event.getView().getTopInventory();
        if (!(topInventory.getHolder() instanceof SellMenuHolder holder)) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!holder.owner().equals(player.getUniqueId())) return;

        int topSize = topInventory.getSize();
        boolean affectsTop = event.getRawSlots().stream().anyMatch(slot -> slot < topSize);
        if (affectsTop) event.setCancelled(true);
    }

    public void handleInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof SellMenuHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!holder.owner().equals(player.getUniqueId())) return;
        if (event.getClickedInventory() == null || event.getClickedInventory().getHolder() != holder) return;

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;
        String action = itemTagStorage.getString(clicked, actionKey);
        if (action == null) return;

        switch (action) {
            case ACTION_PRICE_ADJUST -> handlePriceAdjust(player, holder, clicked);
            case ACTION_AMOUNT_ADJUST -> handleAmountAdjust(holder, clicked);
            case ACTION_PRICE_CUSTOM -> startCustomPriceInput(player, holder);
            case ACTION_DURATION_NEXT -> {
                holder.state().cycleDuration();
                refreshMenu(holder);
            }
            case ACTION_CONFIRM -> handleConfirm(player, holder);
            case ACTION_CANCEL -> player.closeInventory();
            default -> { }
        }
    }

    public void handleAsyncPlayerChat(AsyncPlayerChatEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        SellMenuState state = pendingPriceInputs.get(playerId);
        if (state == null) return;

        event.setCancelled(true);
        pendingPriceInputs.remove(playerId);
        Scheduler.runFor(plugin, event.getPlayer(),
                () -> handleCustomPriceInput(event.getPlayer(), state, event.getMessage()));
    }

    public void handlePlayerQuit(PlayerQuitEvent event) {
        pendingPriceInputs.remove(event.getPlayer().getUniqueId());
    }

    /* =========================
       Internal helpers
       ========================= */

    private void handleAmountAdjust(SellMenuHolder holder, ItemStack clicked) {
        Double raw = itemTagStorage.getDouble(clicked, amountAdjustKey);
        if (raw == null) return;
        holder.state().adjustQuantity(raw.intValue());
        refreshMenu(holder);
    }

    private void handlePriceAdjust(Player player, SellMenuHolder holder, ItemStack clicked) {
        Double amount = itemTagStorage.getDouble(clicked, priceAdjustKey);
        if (amount == null) return;
        double newPrice = EconomyUtils.normalizeCurrency(holder.state().price() + amount);
        if (newPrice < minimumPrice) newPrice = minimumPrice;
        holder.state().setPrice(newPrice);
        refreshMenu(holder);
    }

    private void handleConfirm(Player player, SellMenuHolder holder) {
        SellMenuState state = holder.state();
        if (state.price() < minimumPrice) {
            sendMessage(player, messages.priceMinimum().replace("{minimum}", formatPrice(minimumPrice)));
            refreshMenu(holder);
            return;
        }
        

        AuctionOperationResult result;
        if (holder.target() == Target.LIVE && liveAuctionManager != null) {
            // LIVE flow
            result = liveAuctionManager.createLiveListing(player, state.itemWithQuantity(), state.price(), state.duration());
        } else if (holder.target() == Target.TEAM) {
            // Team auction flow
            result = auctionManager.createTeamListing(player, state.itemWithQuantity(), state.price(), state.duration());
        } else {
            // Normal AH flow (fallback)
            result = auctionManager.createListing(player, state.itemWithQuantity(), state.price(), state.duration());
        }

        if (result.message() != null && !result.message().isEmpty()) {
            player.sendMessage(result.message());
        }
        if (result.success()) {
            player.closeInventory();
        } else {
            refreshMenu(holder);
        }
    }

    
    private void startCustomPriceInput(Player player, SellMenuHolder holder) {
        pendingPriceInputs.put(player.getUniqueId(), holder.state());
        pendingTargets.put(player.getUniqueId(), holder.target());
        player.closeInventory();
        sendMessage(player, messages.pricePrompt());
    }

    private void handleCustomPriceInput(Player player, SellMenuState state, String message) {
        if (player == null || state == null) return;
        Target target = pendingTargets.getOrDefault(player.getUniqueId(), Target.NORMAL);
        pendingTargets.remove(player.getUniqueId());

        String input = message == null ? "" : message.trim();
        if (input.equalsIgnoreCase("cancel")) {
            sendMessage(player, messages.priceEntryCancelled());
            openSellMenu(player, state, target);
            return;
        }
        double value;
        try { value = com.skyblockexp.ezauction.util.NumberShortcutParser.parse(input); }
        catch (IllegalArgumentException ex) {
            sendMessage(player, messages.priceInvalidNumber());
            openSellMenu(player, state, target);
            return;
        }
        if (value <= 0) {
            sendMessage(player, messages.priceMustBePositive());
            openSellMenu(player, state, target);
            return;
        }
        double normalized = EconomyUtils.normalizeCurrency(value);
        if (normalized < minimumPrice) normalized = minimumPrice;

        state.setPrice(normalized);
        sendMessage(player, messages.priceUpdated().replace("{price}", formatPrice(normalized)));
        openSellMenu(player, state, target);
    }

    // buildDurationOptions, resolveLongestDuration, resolveDefaultDurationIndex
    // ... (unchanged from your last version)
    private Duration[] buildDurationOptions(AuctionListingRules rules, List<Duration> configuredOptions) {
        Objects.requireNonNull(rules, "rules");
        TreeSet<Long> minutes = new TreeSet<>();
        boolean usedConfigured = false;
        if (configuredOptions != null) {
            for (Duration option : configuredOptions) {
                if (option == null || option.isNegative() || option.isZero()) continue;
                Duration sanitized = rules.clampDuration(option);
                if (sanitized != null && !sanitized.isNegative() && !sanitized.isZero()) {
                    minutes.add(Math.max(1L, sanitized.toMinutes()));
                    usedConfigured = true;
                }
            }
        }
        if (!usedConfigured) {
            Duration[] defaults = new Duration[] {
                Duration.ofHours(6), Duration.ofHours(12), Duration.ofHours(24), Duration.ofHours(48)
            };
            for (Duration candidate : defaults) {
                Duration sanitized = rules.clampDuration(candidate);
                if (sanitized != null && !sanitized.isNegative() && !sanitized.isZero()) {
                    minutes.add(Math.max(1L, sanitized.toMinutes()));
                }
            }
            Duration defaultDuration = rules.clampDuration(rules.defaultDuration());
            if (defaultDuration != null && !defaultDuration.isNegative() && !defaultDuration.isZero()) {
                minutes.add(Math.max(1L, defaultDuration.toMinutes()));
            }
            Duration maxDuration = rules.maxDuration();
            if (maxDuration != null && !maxDuration.isNegative() && !maxDuration.isZero()) {
                minutes.add(Math.max(1L, maxDuration.toMinutes()));
            }
        }
        if (minutes.isEmpty()) minutes.add(Math.max(1L, Duration.ofHours(24).toMinutes()));
        Duration[] options = new Duration[minutes.size()];
        int index = 0;
        for (Long minute : minutes) {
            options[index++] = Duration.ofMinutes(Math.max(1L, minute));
        }
        return options;
    }

    private Duration resolveLongestDuration(Duration[] options, AuctionListingRules rules) {
        if (options != null && options.length > 0) return options[options.length - 1];
        Duration fallback = rules != null ? rules.maxDuration() : null;
        if (fallback == null || fallback.isNegative() || fallback.isZero()) {
            fallback = rules != null ? rules.defaultDuration() : null;
        }
        if (fallback == null || fallback.isNegative() || fallback.isZero()) fallback = Duration.ofHours(24);
        return fallback;
    }

    private int resolveDefaultDurationIndex(Duration[] options, Duration defaultDuration) {
        if (options == null || options.length == 0 || defaultDuration == null) return 0;
        long targetMinutes = Math.max(1L, defaultDuration.toMinutes());
        for (int i = 0; i < options.length; i++) {
            if (options[i] != null && Math.max(1L, options[i].toMinutes()) == targetMinutes) return i;
        }
        return 0;
    }
}
