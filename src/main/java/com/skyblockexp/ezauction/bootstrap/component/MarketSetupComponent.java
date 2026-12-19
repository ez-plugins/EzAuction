package com.skyblockexp.ezauction.bootstrap.component;

import com.skyblockexp.ezauction.EzAuctionPlugin;
import com.skyblockexp.ezauction.config.AuctionConfiguration;
import com.skyblockexp.ezauction.market.MarketConfiguration;
import com.skyblockexp.ezauction.market.MarketMessages;
import com.skyblockexp.ezauction.market.MarketService;
import com.skyblockexp.ezauction.market.InsightSubcommands;
import com.skyblockexp.ezauction.market.MarketSubcommands;
import com.skyblockexp.ezauction.market.PerkSubcommands;
import com.skyblockexp.ezauction.market.YamlDataFile;
import com.skyblockexp.ezauction.market.timed.TimedAuctionMenu;
import com.skyblockexp.ezauction.market.timed.TimedAuctionService;
import java.io.File;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Wires the market features (price history, categories, watchlist, offline earnings, partial buying and
 * timed bidding) into the services, menus and the {@code /auction} command.
 */
public final class MarketSetupComponent {

    private MarketSetupComponent() {}

    public static MarketService setup(EzAuctionPlugin plugin, AuctionConfiguration configuration,
            ServiceSetupComponent.ServiceSetupResult services, GuiAndCommandSetupComponent.GuiSetupResult gui) {
        File dataFolder = plugin.getDataFolder();
        File configFile = new File(dataFolder, "auction.yml");
        YamlConfiguration yaml = configFile.isFile() ? YamlConfiguration.loadConfiguration(configFile) : new YamlConfiguration();
        MarketConfiguration marketConfiguration = MarketConfiguration.from(yaml.getConfigurationSection("market"));
        MarketMessages messages = MarketMessages.load(plugin, yaml.getString("language", "en"));

        MarketService market = new MarketService(plugin, marketConfiguration, messages,
                services.transactionService::formatCurrency);

        TimedAuctionService timed = new TimedAuctionService(plugin, marketConfiguration.timedAuctions(), messages,
                services.transactionService, services.claimService, services.pendingReturns, services.persistReturns,
                configuration, new YamlDataFile(dataFolder, "timed-auctions.yml", plugin.getLogger()), market);
        market.setTimedAuctions(timed);
        TimedAuctionMenu timedMenu = new TimedAuctionMenu(plugin, timed, messages,
                services.transactionService::formatCurrency, gui.auctionMenu::openBrowser);
        plugin.getServer().getPluginManager().registerEvents(timedMenu, plugin);

        services.auctionManager.configureMarket(market, marketConfiguration.partialBuying().enabled());
        gui.auctionMenu.setMarket(market, timedMenu::open);
        gui.auctionSellMenu.setMarket(market);
        new MarketSubcommands(market, timedMenu::open).all().forEach(gui.auctionCommand::registerSubcommand);

        market.setListingSupplier(services.auctionManager::listActiveListings);
        new InsightSubcommands(market, services.auctionManager, services.transactionHistory).all()
                .forEach(gui.auctionCommand::registerSubcommand);
        new PerkSubcommands(market, services.transactionService, services.claimService, services.pendingReturns,
                services.persistReturns).all().forEach(gui.auctionCommand::registerSubcommand);
        attachPlaceholders(plugin, gui.placeholderExpansion, market);

        market.enable();
        return market;
    }

    /** Gives the PlaceholderAPI expansion (when PlaceholderAPI is installed) access to the market data. */
    private static void attachPlaceholders(EzAuctionPlugin plugin, Object expansion, MarketService market) {
        if (expansion == null) {
            return;
        }
        try {
            expansion.getClass().getMethod("setMarket", MarketService.class).invoke(expansion, market);
        } catch (ReflectiveOperationException | LinkageError ex) {
            plugin.getLogger().warning("Could not enable the market placeholders: " + ex.getMessage());
        }
    }
}
