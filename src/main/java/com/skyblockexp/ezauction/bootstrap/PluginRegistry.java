package com.skyblockexp.ezauction.bootstrap;

import com.skyblockexp.ezauction.storage.mysql.MysqlAuctionListingStorage;
import com.skyblockexp.ezauction.config.AuctionStorageConfiguration;
import com.skyblockexp.ezauction.EzAuctionPlugin;
import com.skyblockexp.ezauction.bootstrap.component.CompatibilityAndStorageComponent;
import com.skyblockexp.ezauction.bootstrap.component.EconomySetupComponent;
import com.skyblockexp.ezauction.bootstrap.component.GuiAndCommandSetupComponent;
import com.skyblockexp.ezauction.bootstrap.component.ServiceSetupComponent;
import com.skyblockexp.ezauction.command.BidCommand;
import com.skyblockexp.ezauction.compat.Scheduler;
import com.skyblockexp.ezauction.config.OrdersOnlyConfig;
import com.skyblockexp.ezauction.command.DiscordCommand;
import com.skyblockexp.ezauction.command.LiveAuctionCommand;
import com.skyblockexp.ezauction.command.OrderCommand;
import com.skyblockexp.ezauction.command.OrdersOnlyGate;
import com.skyblockexp.ezauction.command.OrdersCommand;
import com.skyblockexp.ezauction.config.AuctionConfiguration;
import com.skyblockexp.ezauction.config.AuctionConfigurationLoader;
import com.skyblockexp.ezauction.gui.listener.AuctionActivityMenuListener;
import com.skyblockexp.ezauction.gui.menu.AuctionHistoryGUI;
import com.skyblockexp.ezauction.gui.listener.AuctionHistoryListener;
import com.skyblockexp.ezauction.gui.listener.AuctionReturnListener;
import com.skyblockexp.ezauction.gui.listener.AuctionSellMenuListener;
import com.skyblockexp.ezauction.hologram.AuctionHologramListener;
import com.skyblockexp.ezauction.integration.DiscordIntegration;
import com.skyblockexp.ezauction.integration.DiscordWebhookNotifier;
import com.skyblockexp.ezauction.live.LiveAuctionChatFilter;
import com.skyblockexp.ezauction.live.LiveAuctionEnqueueListener;
import java.io.File;
import java.io.IOException;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.entity.Player;

/**
 * Lightweight registry used by the plugin to expose configuration and integrations.
 */
public final class PluginRegistry {
    private final EzAuctionPlugin plugin;
    public DiscordIntegration discordIntegration;
    public DiscordWebhookNotifier discordWebhookNotifier;
    private AuctionConfiguration configuration;

    private GuiAndCommandSetupComponent.GuiSetupResult guiResult;
    private ServiceSetupComponent.ServiceSetupResult serviceResult;
    private com.skyblockexp.ezauction.market.MarketService market;
    private CompatibilityAndStorageComponent.Result storageResult;

    public PluginRegistry(EzAuctionPlugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        try {
            this.configuration = AuctionConfigurationLoader.load(plugin);
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed to load auction configuration: " + t.getMessage());
            this.configuration = AuctionConfiguration.defaultConfiguration();
        }
        try {
            this.discordIntegration = new DiscordIntegration(plugin);
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed to initialize Discord integration: " + t.getMessage());
            this.discordIntegration = null;
        }
        try {
            this.discordWebhookNotifier = new DiscordWebhookNotifier(plugin);
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed to initialize Discord webhook notifier: " + t.getMessage());
            this.discordWebhookNotifier = null;
        }
    }

    public boolean enableAll() {
        plugin.getLogger().info("[Bootstrap] enableAll() starting.");
        try {
            plugin.getLogger().info("[Bootstrap] Step 1/5 - economy (Vault)...");
            Economy economy = new EconomySetupComponent().setup(plugin);
            if (economy == null) {
                plugin.getLogger().severe("[Bootstrap] Economy setup failed - commands will NOT be registered.");
                return false;
            }
            plugin.getLogger().info("[Bootstrap] Step 1/5 OK - economy: " + economy.getName());

            plugin.getLogger().info("[Bootstrap] Step 2/5 - storage and compat layer...");
            storageResult = new CompatibilityAndStorageComponent().setup(plugin, configuration);
            plugin.getLogger().info("[Bootstrap] Step 2/5 OK.");

            plugin.getLogger().info("[Bootstrap] Step 3/5 - services...");
            serviceResult = ServiceSetupComponent.setupAll(
                    plugin, configuration, economy,
                    storageResult.listingStorage, storageResult.historyStorage,
                    storageResult.compatibilityFacade);
            this.discordIntegration = serviceResult.discordIntegration;
            plugin.getLogger().info("[Bootstrap] Step 3/5 OK.");

            plugin.getLogger().info("[Bootstrap] Step 4/5 - GUIs and command objects...");
            guiResult = GuiAndCommandSetupComponent.setupAll(
                    plugin, configuration,
                    serviceResult.auctionManager, serviceResult.transactionService,
                    serviceResult.transactionHistory, serviceResult.liveAuctionService,
                    serviceResult.liveBidSessionRegistry,
                    storageResult.compatibilityFacade,
                    storageResult.compatibilityFacade.itemTagStorage(),
                    serviceResult.claimService);
            // Wire bid menu into picker so joining an auction opens the bid GUI
            guiResult.liveAuctionPickerMenu.setBidMenu(guiResult.bidMenu);
            try {
                market = com.skyblockexp.ezauction.bootstrap.component.MarketSetupComponent.setup(
                        plugin, configuration, serviceResult, guiResult);
            } catch (Throwable t) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE,
                        "[Bootstrap] Market features failed to start; the rest of the plugin keeps working.", t);
            }
            plugin.getLogger().info("[Bootstrap] Step 4/5 OK.");

            plugin.getLogger().info("[Bootstrap] Step 5/5 - registering commands and listeners...");
            registerCommands();
            registerListeners();
            plugin.getLogger().info("[Bootstrap] Step 5/5 OK - all commands registered.");
            return true;

        } catch (Throwable t) {
            plugin.getLogger().severe("[Bootstrap] FATAL during enableAll() - commands will NOT work!");
            java.util.logging.Logger.getLogger(plugin.getName())
                    .log(java.util.logging.Level.SEVERE, "[Bootstrap] Stack trace:", t);
            return false;
        }
    }

    private void registerCommands() {
        registerCommand("auction", guiResult.auctionCommand, guiResult.auctionCommand);

        LiveAuctionCommand liveCmd = new LiveAuctionCommand(
                serviceResult.auctionManager, guiResult.liveAuctionMenu,
                guiResult.auctionSellMenu, configuration.commandMessageConfiguration(),
                serviceResult.liveAuctionService, configuration.backendMessages().live());
        String ordersOnlyMessage = configuration.commandMessageConfiguration().general().ordersOnly();
        OrdersOnlyGate liveGate = new OrdersOnlyGate(liveCmd, ordersOnlyMessage);
        registerCommand("liveauction", liveGate, liveGate);

        registerCommand("orders", new OrdersCommand(guiResult.auctionOrderMenu, guiResult.auctionMenu), null);
        registerCommand("order", new OrderCommand(guiResult.auctionOrderMenu, guiResult.auctionCommand), null);
        registerCommand("auctiondiscord", new DiscordCommand(serviceResult.discordIntegration), null);

        if (guiResult.hologramCommand != null) {
            registerCommand("auctionhologram", guiResult.hologramCommand, null);
        } else if (plugin.getCommand("auctionhologram") != null) {
            // Holograms may have been switched off by a reload: drop the previous executor.
            plugin.getCommand("auctionhologram").setExecutor(null);
        }

        AuctionHistoryListener historyListener = new AuctionHistoryListener(guiResult.auctionMenu::openBrowser);
        registerCommand("auctionhistory", (sender, command, label, args) -> {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(ChatColor.RED + "This command is for players only.");
                return true;
            }
            if (!player.hasPermission("ezauction.auction.history")) {
                player.sendMessage(ChatColor.RED + "You do not have permission to use this command.");
                return true;
            }
            if (args.length > 0 && !player.hasPermission("ezauction.auction.history.others")) {
                player.sendMessage(ChatColor.RED + "You do not have permission to view other players' history.");
                return true;
            }
            Player target = player;
            if (args.length > 0) {
                target = plugin.getServer().getPlayer(args[0]);
                if (target == null) {
                    player.sendMessage(ChatColor.RED + "Player not found: " + args[0]);
                    return true;
                }
            }
            AuctionHistoryGUI gui = new AuctionHistoryGUI(
                    player, target, player.hasPermission("ezauction.auction.history.others"),
                    serviceResult.transactionHistory);
            historyListener.registerGUI(player, gui);
            gui.open(AuctionHistoryGUI.Tab.SALES);
            return true;
        }, null);
        plugin.getServer().getPluginManager().registerEvents(historyListener, plugin);

        BidCommand bidCommand = new BidCommand(
                serviceResult.auctionManager,
                serviceResult.liveAuctionService,
                serviceResult.liveBidSessionRegistry,
                serviceResult.playerLivePreferencesManager,
                guiResult.liveAuctionPickerMenu,
                guiResult.bidMenu,
                configuration.backendMessages().live());
        OrdersOnlyGate bidGate = new OrdersOnlyGate(bidCommand, ordersOnlyMessage);
        registerCommand("bid", bidGate, bidGate);
    }

    private void registerListeners() {
        plugin.getServer().getPluginManager().registerEvents(guiResult.auctionMenu, plugin);
        plugin.getServer().getPluginManager().registerEvents(guiResult.liveAuctionMenu, plugin);
        guiResult.liveAuctionMenu.setSellMenu(guiResult.auctionSellMenu);
        plugin.getServer().getPluginManager().registerEvents(guiResult.auctionOrderMenu, plugin);
        plugin.getServer().getPluginManager().registerEvents(
                new AuctionSellMenuListener(guiResult.auctionSellMenu), plugin);
        plugin.getServer().getPluginManager().registerEvents(
                new AuctionActivityMenuListener(
                        guiResult.auctionActivityMenu, guiResult.auctionMenu,
                        storageResult.compatibilityFacade.itemTagStorage()), plugin);
        plugin.getServer().getPluginManager().registerEvents(
                new AuctionReturnListener(serviceResult.claimService), plugin);
        plugin.getServer().getPluginManager().registerEvents(
                new LiveAuctionEnqueueListener(serviceResult.liveAuctionService,
                        configuration.backendMessages().live()), plugin);
        plugin.getServer().getPluginManager().registerEvents(guiResult.liveAuctionPickerMenu, plugin);
        plugin.getServer().getPluginManager().registerEvents(guiResult.bidMenu, plugin);
        plugin.getServer().getPluginManager().registerEvents(guiResult.claimMenu, plugin);
        if (configuration.liveAuctionConfiguration().countdownConfiguration().chatFilterFeatureEnabled()) {
            plugin.getServer().getPluginManager().registerEvents(
                    new LiveAuctionChatFilter(serviceResult.liveBidSessionRegistry,
                            serviceResult.playerLivePreferencesManager), plugin);
        }
        if (guiResult.hologramManager != null) {
            plugin.getServer().getPluginManager().registerEvents(
                    new AuctionHologramListener(guiResult.hologramManager), plugin);
        }
    }

    private void registerCommand(String name, CommandExecutor executor, TabCompleter completer) {
        PluginCommand cmd = plugin.getCommand(name);
        if (cmd == null) {
            plugin.getLogger().warning("[Bootstrap] /" + name + " not found in plugin.yml - skipping.");
            return;
        }
        cmd.setExecutor(executor);
        if (completer != null) {
            cmd.setTabCompleter(completer);
        }
        plugin.getLogger().info("[Bootstrap]   registered /" + name);
    }

    /** Stops every component, flushing pending writes before the storage backends close. */
    public void disableAll() {
        if (market != null) {
            disableSafely("market features", market::disable);
        }
        if (guiResult != null && guiResult.hologramManager != null) {
            disableSafely("holograms", guiResult.hologramManager::disable);
        }
        if (serviceResult != null) {
            // Live auctions first: this refunds bids that are still held in escrow.
            disableSafely("live auctions", serviceResult.liveAuctionService::disable);
            disableSafely("auction data", serviceResult.auctionManager::disable);
            disableSafely("transaction history", serviceResult.transactionHistory::disable);
            disableSafely("live preferences", serviceResult.playerLivePreferencesManager::close);
            // Queued writes must reach storage before it closes, or before a reload reads it again.
            disableSafely("pending writes", serviceResult.flushPersistence);
        }
        if (storageResult != null) {
            disableSafely("listing storage", storageResult.listingStorage::close);
            disableSafely("history storage", storageResult.historyStorage::close);
        }
        if (guiResult != null) {
            disableSafely("placeholders", () -> unregisterPlaceholders(guiResult.placeholderExpansion));
            if (guiResult.metrics != null) {
                disableSafely("metrics", guiResult.metrics::shutdown);
            }
        }
        market = null;
        guiResult = null;
        serviceResult = null;
        storageResult = null;
    }

    private void unregisterPlaceholders(Object expansion) {
        if (expansion == null) {
            return;
        }
        try {
            expansion.getClass().getMethod("unregister").invoke(expansion);
        } catch (ReflectiveOperationException | LinkageError ex) {
            plugin.getLogger().warning("Could not unregister the PlaceholderAPI placeholders: " + ex.getMessage());
        }
    }

    private void disableSafely(String component, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Failed to shut down " + component + ".", ex);
        }
    }

    public AuctionConfiguration getConfiguration() {
        return configuration;
    }

    /**
     * Re-reads every configuration file and restarts the plugin's components with the result, without a
     * server restart. Stored data is flushed first and loaded again; running live auctions are cancelled and
     * their bids refunded.
     *
     * <p>On Folia a running plugin cannot be restarted from a command, so only the item restrictions and the
     * sales tax are applied there.</p>
     *
     * @return {@code true} if everything was reloaded, {@code false} if only restrictions and sales tax were
     * @throws IllegalStateException if a file is not valid YAML, the storage settings changed, or the data
     *         cannot be saved and read back (nothing changes); or if the restart itself failed, which disables
     *         the plugin
     */
    public boolean reload() {
        requireValidYaml();
        AuctionConfiguration loaded = AuctionConfigurationLoader.load(plugin);
        if (Scheduler.isFolia()) {
            this.configuration = loaded;
            if (serviceResult != null) {
                serviceResult.transactionService.setSalesTax(loaded.salesTax(), loaded.backendMessages().restrictions());
            }
            return false;
        }
        requireSafeToDropData(loaded);
        // Close menus while their listeners are still registered, so held items are handed back.
        closePluginMenus();
        HandlerList.unregisterAll(plugin);
        disableAll();
        plugin.getServer().getScheduler().cancelTasks(plugin);

        plugin.ensureDefaultConfig();
        OrdersOnlyConfig.load(plugin);
        load();
        if (!enableAll() || !storageMatches(configuration)) {
            // Half-started components must not keep serving commands.
            plugin.getServer().getPluginManager().disablePlugin(plugin);
            throw new IllegalStateException("the plugin could not restart and was disabled, check the console");
        }
        return true;
    }

    /** Everything that is only in memory must be provably in storage before the plugin is torn down. */
    private void requireSafeToDropData(AuctionConfiguration loaded) {
        if (serviceResult == null) {
            return;
        }
        if (!loaded.storageConfiguration().equals(configuration.storageConfiguration())) {
            throw new IllegalStateException("storage settings changed; restart the server to apply them");
        }
        if (!storageMatches(configuration)) {
            throw new IllegalStateException("MySQL is configured but YAML files are in use; restart the server");
        }
        try {
            serviceResult.checkpoint.run();
            if (market != null) {
                market.checkpoint();
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Reload cancelled: could not save data.", ex);
            throw new IllegalStateException("data could not be saved and read back, so nothing was reloaded ("
                    + ex.getMessage() + ")", ex);
        }
    }

    /** False when MySQL is configured but the storage factory fell back to YAML. */
    private boolean storageMatches(AuctionConfiguration current) {
        return current.storageConfiguration().type() != AuctionStorageConfiguration.StorageType.MYSQL
                || current.storageConfiguration().mysql() == null
                || storageResult != null && storageResult.listingStorage instanceof MysqlAuctionListingStorage;
    }

    /** Throws before anything is torn down when a configuration file cannot be parsed. */
    private void requireValidYaml() {
        for (String path : PluginConfigs.CONFIG_FILES) {
            File file = new File(plugin.getDataFolder(), path);
            if (!file.isFile()) {
                continue;
            }
            try {
                new YamlConfiguration().load(file);
            } catch (IOException | InvalidConfigurationException ex) {
                throw new IllegalStateException(path + " is not valid: " + ex.getMessage(), ex);
            }
        }
    }

    /** Closes this plugin's menus. Some are created without a holder, so those are closed too. */
    private void closePluginMenus() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            Inventory top = player.getOpenInventory().getTopInventory();
            InventoryHolder holder = top == null ? null : top.getHolder();
            if (top != null && (holder == null || holder.getClass().getName().startsWith("com.skyblockexp.ezauction."))) {
                player.closeInventory();
            }
        }
    }

    public void reloadDiscordIntegrations() {
        try {
            this.discordIntegration = new DiscordIntegration(plugin);
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed to reload Discord integration: " + t.getMessage());
            this.discordIntegration = null;
        }
        try {
            this.discordWebhookNotifier = new DiscordWebhookNotifier(plugin);
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed to reload Discord webhook notifier: " + t.getMessage());
            this.discordWebhookNotifier = null;
        }
    }
}
