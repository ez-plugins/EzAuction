package com.skyblockexp.ezauction.market.timed;

import com.skyblockexp.ezauction.claim.AuctionClaimService;
import com.skyblockexp.ezauction.compat.Scheduler;
import com.skyblockexp.ezauction.config.AuctionConfiguration;
import com.skyblockexp.ezauction.config.SalesTaxConfiguration;
import com.skyblockexp.ezauction.event.TimedAuctionBidEvent;
import com.skyblockexp.ezauction.event.TimedAuctionEndEvent;
import com.skyblockexp.ezauction.market.MarketConfiguration;
import com.skyblockexp.ezauction.market.MarketHooks;
import com.skyblockexp.ezauction.market.MarketMessages;
import com.skyblockexp.ezauction.market.YamlDataFile;
import com.skyblockexp.ezauction.model.AuctionListing;
import com.skyblockexp.ezauction.model.AuctionOperationResult;
import com.skyblockexp.ezauction.service.AuctionRestrictionValidator;
import com.skyblockexp.ezauction.transaction.AuctionTransactionService;
import com.skyblockexp.ezauction.util.EconomyUtils;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Timed bidding next to the fixed-price listings. Bids are escrowed (withdrawn up front and refunded when
 * outbid); when the clock runs out the item goes to the highest bidder and the seller is paid minus sales tax.
 * Independent of the broadcast-style live auctions.
 */
public final class TimedAuctionService {

    private static final String ID_CHARS = "abcdefghjkmnpqrstuvwxyz23456789";

    private final JavaPlugin plugin;
    private final MarketConfiguration.TimedAuctions settings;
    private final MarketMessages messages;
    private final AuctionTransactionService transactions;
    private final AuctionClaimService claimService;
    private final Map<UUID, List<ItemStack>> pendingReturns;
    private final Runnable persistReturns;
    private final AuctionConfiguration configuration;
    private final YamlDataFile file;
    private final MarketHooks hooks;
    private final Map<String, TimedAuction> auctions = new ConcurrentHashMap<>();
    private Scheduler.Task task;

    public TimedAuctionService(JavaPlugin plugin, MarketConfiguration.TimedAuctions settings,
            MarketMessages messages, AuctionTransactionService transactions, AuctionClaimService claimService,
            Map<UUID, List<ItemStack>> pendingReturns, Runnable persistReturns, AuctionConfiguration configuration,
            YamlDataFile file, MarketHooks hooks) {
        this.plugin = plugin;
        this.settings = settings;
        this.messages = messages;
        this.transactions = transactions;
        this.claimService = claimService;
        this.pendingReturns = pendingReturns;
        this.persistReturns = persistReturns != null ? persistReturns : () -> {};
        this.configuration = configuration;
        this.file = file;
        this.hooks = hooks != null ? hooks : MarketHooks.NONE;
    }

    public boolean enabled() {
        return settings.enabled();
    }

    public MarketConfiguration.TimedAuctions settings() {
        return settings;
    }

    // ------------------------------------------------------------------ lifecycle

    public void enable() {
        load();
        if (task == null && plugin != null) {
            task = Scheduler.runTimer(plugin, this::tick, 40L, 20L);
        }
    }

    public void disable() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        save();
    }

    /** Settles every auction whose time has run out. */
    public void tick() {
        long now = System.currentTimeMillis();
        for (TimedAuction auction : new ArrayList<>(auctions.values())) {
            if (auction.isEnded(now)) {
                settle(auction);
            }
        }
    }

    // ------------------------------------------------------------------ queries

    public List<TimedAuction> active() {
        List<TimedAuction> list = new ArrayList<>(auctions.values());
        list.sort(Comparator.comparingLong(TimedAuction::endMillis));
        return list;
    }

    public TimedAuction find(String id) {
        return id == null ? null : auctions.get(id.toLowerCase(java.util.Locale.ROOT));
    }

    public long countBySeller(UUID seller) {
        return auctions.values().stream().filter(a -> a.sellerId().equals(seller)).count();
    }

    /** Lowest amount a new bid has to reach. */
    public double minimumNextBid(TimedAuction auction) {
        if (!auction.hasBids()) {
            return auction.startingBid();
        }
        double step = Math.max(settings.minIncrementFlat(),
                auction.highestBid() * settings.minIncrementPercent() / 100.0D);
        return EconomyUtils.normalizeCurrency(auction.highestBid() + step);
    }

    // ------------------------------------------------------------------ creating

    public AuctionOperationResult create(Player seller, ItemStack item, double startingBid, Duration duration) {
        if (!settings.enabled()) {
            return AuctionOperationResult.failure(messages.get("timed.disabled"));
        }
        if (item == null || item.getType() == Material.AIR || item.getAmount() <= 0) {
            return AuctionOperationResult.failure(messages.get("timed.item-required"));
        }
        double start = EconomyUtils.normalizeCurrency(startingBid);
        if (start <= 0.0D) {
            return AuctionOperationResult.failure(messages.get("timed.invalid-amount"));
        }
        Optional<AuctionOperationResult> restriction =
                new AuctionRestrictionValidator(configuration, transactions).validate(seller, item, start);
        if (restriction.isPresent()) {
            return restriction.get();
        }
        long minutes = duration != null ? duration.toMinutes() : settings.defaultDurationMinutes();
        if (minutes < settings.minDurationMinutes() || minutes > settings.maxDurationMinutes()) {
            return AuctionOperationResult.failure(messages.get("timed.duration-range",
                    "min", String.valueOf(settings.minDurationMinutes()),
                    "max", String.valueOf(settings.maxDurationMinutes())));
        }
        if (countBySeller(seller.getUniqueId()) >= settings.maxPerPlayer()) {
            return AuctionOperationResult.failure(messages.get("timed.limit", "max", String.valueOf(settings.maxPerPlayer())));
        }
        ItemStack listed = item.clone();
        if (!seller.getInventory().containsAtLeast(listed, listed.getAmount())) {
            return AuctionOperationResult.failure(messages.get("timed.not-enough-items"));
        }
        if (!seller.getInventory().removeItem(listed.clone()).isEmpty()) {
            return AuctionOperationResult.failure(messages.get("timed.not-enough-items"));
        }
        String id = newId();
        TimedAuction auction = new TimedAuction(id, seller.getUniqueId(), seller.getName(), listed, start,
                System.currentTimeMillis() + minutes * 60_000L);
        auctions.put(id, auction);
        save();
        hooks.onListed(asListing(auction), seller);
        return AuctionOperationResult.success(messages.get("timed.created", "id", id,
                "item", describe(listed), "price", transactions.formatCurrency(start),
                "duration", formatMinutes(minutes)));
    }

    // ------------------------------------------------------------------ bidding

    public AuctionOperationResult bid(Player bidder, String auctionId, double rawAmount) {
        if (!settings.enabled()) {
            return AuctionOperationResult.failure(messages.get("timed.disabled"));
        }
        TimedAuction auction = find(auctionId);
        if (auction == null) {
            return AuctionOperationResult.failure(messages.get("timed.not-found"));
        }
        double amount = EconomyUtils.normalizeCurrency(rawAmount);
        long now = System.currentTimeMillis();
        if (auction.isEnded(now)) {
            return AuctionOperationResult.failure(messages.get("timed.ended"));
        }
        if (auction.sellerId().equals(bidder.getUniqueId())) {
            return AuctionOperationResult.failure(messages.get("timed.own-auction"));
        }
        if (bidder.getUniqueId().equals(auction.highestBidderId()) && amount <= auction.highestBid()) {
            return AuctionOperationResult.failure(messages.get("timed.already-highest"));
        }
        double minimum = minimumNextBid(auction);
        if (amount < minimum) {
            return AuctionOperationResult.failure(messages.get("timed.bid-too-low",
                    "minimum", transactions.formatCurrency(minimum)));
        }
        TimedAuctionBidEvent event = new TimedAuctionBidEvent(auction.id(), auction.sellerId(), auction.item(), bidder, amount);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return AuctionOperationResult.failure(messages.get("timed.bid-cancelled"));
        }
        AuctionOperationResult withdrawn = transactions.withdrawBuyer(bidder, amount);
        if (!withdrawn.success()) {
            return withdrawn;
        }

        UUID previousId;
        double previousAmount;
        boolean extended = false;
        synchronized (auction) {
            // Re-check under the lock: another bid or the end of the auction may have raced us.
            if (auction.isEnded(System.currentTimeMillis()) || amount < minimumNextBid(auction)) {
                transactions.refundBuyer(bidder, amount);
                return AuctionOperationResult.failure(messages.get("timed.bid-too-low",
                        "minimum", transactions.formatCurrency(minimumNextBid(auction))));
            }
            previousId = auction.highestBidderId();
            previousAmount = auction.highestBid();
            auction.applyBid(bidder.getUniqueId(), bidder.getName(), amount);
            long remaining = auction.endMillis() - System.currentTimeMillis();
            if (settings.antiSnipeSeconds() > 0 && remaining < settings.antiSnipeSeconds() * 1000L) {
                auction.extendTo(System.currentTimeMillis() + settings.antiSnipeExtendSeconds() * 1000L);
                extended = true;
            }
        }
        if (previousId != null) {
            transactions.refundOrderBuyer(previousId, previousAmount);
            Player outbid = Bukkit.getPlayer(previousId);
            if (outbid != null && !previousId.equals(bidder.getUniqueId())) {
                outbid.sendMessage(messages.get("timed.outbid", "item", describe(auction.item()),
                        "amount", transactions.formatCurrency(amount), "id", auction.id()));
            }
        }
        Player seller = Bukkit.getPlayer(auction.sellerId());
        if (seller != null) {
            seller.sendMessage(messages.get("timed.seller-bid", "item", describe(auction.item()),
                    "player", bidder.getName(), "amount", transactions.formatCurrency(amount)));
        }
        save();
        String message = messages.get("timed.bid-placed", "amount", transactions.formatCurrency(amount),
                "item", describe(auction.item()));
        if (extended) {
            message += " " + messages.get("timed.extended", "seconds", String.valueOf(settings.antiSnipeExtendSeconds()));
        }
        return AuctionOperationResult.success(message);
    }

    /** Lets a seller withdraw an auction that has not received any bids yet. */
    public AuctionOperationResult cancel(UUID requester, String auctionId, boolean force) {
        TimedAuction auction = find(auctionId);
        if (auction == null) {
            return AuctionOperationResult.failure(messages.get("timed.not-found"));
        }
        if (!force && !auction.sellerId().equals(requester)) {
            return AuctionOperationResult.failure(messages.get("timed.not-yours"));
        }
        synchronized (auction) {
            if (auction.hasBids() && !force) {
                return AuctionOperationResult.failure(messages.get("timed.has-bids"));
            }
            if (!auctions.remove(auction.id(), auction)) {
                return AuctionOperationResult.failure(messages.get("timed.not-found"));
            }
        }
        if (auction.hasBids()) {
            transactions.refundOrderBuyer(auction.highestBidderId(), auction.highestBid());
        }
        giveOrStore(auction.sellerId(), auction.item());
        save();
        return AuctionOperationResult.success(messages.get("timed.cancelled", "item", describe(auction.item())));
    }

    // ------------------------------------------------------------------ settling

    void settle(TimedAuction auction) {
        if (!auctions.remove(auction.id(), auction)) {
            return; // already settled
        }
        ItemStack item = auction.item();
        if (!auction.hasBids()) {
            giveOrStore(auction.sellerId(), item);
            Player seller = Bukkit.getPlayer(auction.sellerId());
            if (seller != null) {
                seller.sendMessage(messages.get("timed.expired-no-bids", "item", describe(item)));
            }
            Bukkit.getPluginManager().callEvent(new TimedAuctionEndEvent(auction.id(), auction.sellerId(), item, null, 0.0D));
            save();
            return;
        }
        UUID winnerId = auction.highestBidderId();
        double price = auction.highestBid();
        AuctionTransactionService.TaxQuote tax = transactions.quoteSalesTax(auction.sellerId(), price,
                SalesTaxConfiguration.Channel.LISTING);
        double net = price - tax.tax();
        AuctionOperationResult paid = transactions.creditSeller(auction.sellerId(), net);
        if (!paid.success()) {
            // Never lose the item or the money: put the auction back and retry on the next tick.
            auctions.put(auction.id(), auction);
            plugin.getLogger().warning("[TimedAuction] Could not pay seller for auction " + auction.id() + ": " + paid.message());
            return;
        }
        giveOrStore(winnerId, item);
        Player winner = Bukkit.getPlayer(winnerId);
        if (winner != null) {
            winner.sendMessage(messages.get("timed.won", "item", describe(item), "amount", transactions.formatCurrency(price)));
        }
        Player seller = Bukkit.getPlayer(auction.sellerId());
        if (seller != null) {
            seller.sendMessage(messages.get("timed.sold", "item", describe(item), "amount",
                    transactions.formatCurrency(price), "player", auction.highestBidderName()));
            transactions.notifyTaxDeducted(auction.sellerId(), price, tax);
        }
        hooks.onSold(asListing(auction), item, winnerId, auction.highestBidderName(), price, net);
        Bukkit.getPluginManager().callEvent(new TimedAuctionEndEvent(auction.id(), auction.sellerId(), item, winnerId, price));
        save();
    }

    private void giveOrStore(UUID playerId, ItemStack item) {
        Player online = Bukkit.getPlayer(playerId);
        if (online != null && online.isOnline()) {
            ItemStack give = item.clone();
            Scheduler.runOwned(online, () -> {
                Map<Integer, ItemStack> leftover = online.getInventory().addItem(give.clone());
                if (leftover.isEmpty()) {
                    return;
                }
                leftover.values().forEach(rest -> claimService.storeReturnItem(playerId, rest, pendingReturns));
                online.sendMessage(messages.get("timed.stored"));
                persistReturns.run();
            }, () -> {
                claimService.storeReturnItem(playerId, give.clone(), pendingReturns);
                persistReturns.run();
            });
            return;
        } else {
            claimService.storeReturnItem(playerId, item, pendingReturns);
        }
        persistReturns.run();
    }

    // ------------------------------------------------------------------ persistence

    private void load() {
        if (file == null) {
            return;
        }
        ConfigurationSection root = file.load().getConfigurationSection("auctions");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            ItemStack item = s != null ? s.getItemStack("item") : null;
            String sellerRaw = s != null ? s.getString("seller") : null;
            if (item == null || sellerRaw == null) {
                continue;
            }
            try {
                TimedAuction auction = new TimedAuction(id, UUID.fromString(sellerRaw), s.getString("seller-name", "?"),
                        item, s.getDouble("start"), s.getLong("end"));
                String bidder = s.getString("bidder");
                if (bidder != null) {
                    auction.restoreBid(UUID.fromString(bidder), s.getString("bidder-name", "?"),
                            s.getDouble("bid"), s.getInt("bids"));
                }
                auctions.put(id, auction);
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("[TimedAuction] Skipping corrupt auction entry " + id);
            }
        }
    }

    public YamlDataFile dataFile() {
        return file;
    }

    public void save() {
        if (file == null) {
            return;
        }
        YamlConfiguration yaml = new YamlConfiguration();
        for (TimedAuction a : auctions.values()) {
            String base = "auctions." + a.id();
            yaml.set(base + ".seller", a.sellerId().toString());
            yaml.set(base + ".seller-name", a.sellerName());
            yaml.set(base + ".item", a.item());
            yaml.set(base + ".start", a.startingBid());
            yaml.set(base + ".end", a.endMillis());
            if (a.hasBids()) {
                yaml.set(base + ".bidder", a.highestBidderId().toString());
                yaml.set(base + ".bidder-name", a.highestBidderName());
                yaml.set(base + ".bid", a.highestBid());
                yaml.set(base + ".bids", a.bidCount());
            }
        }
        file.save(yaml);
    }

    // ------------------------------------------------------------------ helpers

    private String newId() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        while (true) {
            StringBuilder id = new StringBuilder();
            for (int i = 0; i < 5; i++) {
                id.append(ID_CHARS.charAt(random.nextInt(ID_CHARS.length())));
            }
            if (!auctions.containsKey(id.toString())) {
                return id.toString();
            }
        }
    }

    private AuctionListing asListing(TimedAuction auction) {
        return new AuctionListing(auction.id(), auction.sellerId(), auction.currentPrice(), auction.endMillis(),
                auction.item(), 0.0D, null);
    }

    public static String describe(ItemStack item) {
        int amount = Math.max(1, item.getAmount());
        var meta = item.getItemMeta();
        String name;
        if (meta != null && meta.hasDisplayName()) {
            name = org.bukkit.ChatColor.stripColor(meta.getDisplayName());
        } else {
            String lower = item.getType().name().toLowerCase(java.util.Locale.ENGLISH).replace('_', ' ');
            name = Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
        }
        return amount + "x " + name;
    }

    public static String formatMinutes(long minutes) {
        if (minutes >= 1440 && minutes % 1440 == 0) {
            return (minutes / 1440) + "d";
        }
        if (minutes >= 60 && minutes % 60 == 0) {
            return (minutes / 60) + "h";
        }
        return minutes + "m";
    }

    public static String formatRemaining(long millis) {
        long seconds = Math.max(0, millis / 1000);
        long d = seconds / 86400;
        long h = (seconds % 86400) / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        if (d > 0) {
            return d + "d " + h + "h";
        }
        if (h > 0) {
            return h + "h " + m + "m";
        }
        if (m > 0) {
            return m + "m " + s + "s";
        }
        return s + "s";
    }
}
