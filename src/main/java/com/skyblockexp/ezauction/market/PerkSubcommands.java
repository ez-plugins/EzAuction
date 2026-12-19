package com.skyblockexp.ezauction.market;

import com.skyblockexp.ezauction.claim.AuctionClaimService;
import com.skyblockexp.ezauction.command.AuctionSubcommand;
import com.skyblockexp.ezauction.compat.Scheduler;
import com.skyblockexp.ezauction.event.AuctionGiftEvent;
import com.skyblockexp.ezauction.model.AuctionListing;
import com.skyblockexp.ezauction.model.AuctionOperationResult;
import com.skyblockexp.ezauction.transaction.AuctionTransactionService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** {@code /auction gift} and {@code /auction feature}. Both are plain commands, so Bedrock players can use them. */
public final class PerkSubcommands {

    private final MarketService market;
    private final AuctionTransactionService transactions;
    private final AuctionClaimService claims;
    private final Map<UUID, List<ItemStack>> pendingReturns;
    private final Runnable persistReturns;

    public PerkSubcommands(MarketService market, AuctionTransactionService transactions, AuctionClaimService claims,
            Map<UUID, List<ItemStack>> pendingReturns, Runnable persistReturns) {
        this.market = market;
        this.transactions = transactions;
        this.claims = claims;
        this.pendingReturns = pendingReturns;
        this.persistReturns = persistReturns;
    }

    public List<AuctionSubcommand> all() {
        return List.of(new Gift(), new Feature());
    }

    private MarketMessages msg() {
        return market.messages();
    }

    // ------------------------------------------------------------------ /auction gift

    /** A gift waiting for the sender's confirmation. */
    private record PendingGift(UUID recipient, ItemStack item, long expiresAt) {}

    private final class Gift implements AuctionSubcommand {
        private final Map<UUID, PendingGift> pending = new ConcurrentHashMap<>();

        @Override
        public String name() {
            return "gift";
        }

        @Override
        public String permission() {
            return "ezauction.auction.gift";
        }

        @Override
        public void execute(Player player, String label, String[] args) {
            MarketConfiguration.Gifting settings = market.configuration().gifting();
            if (!settings.enabled()) {
                player.sendMessage(msg().get("gift.disabled"));
                return;
            }
            if (!player.hasPermission(permission())) {
                player.sendMessage(msg().get("no-permission"));
                return;
            }
            if (args.length >= 2 && args[1].equalsIgnoreCase("confirm")) {
                PendingGift gift = pending.remove(player.getUniqueId());
                if (gift == null || gift.expiresAt() < System.currentTimeMillis()) {
                    player.sendMessage(msg().get("gift.nothing-pending"));
                    return;
                }
                complete(player, gift);
                return;
            }
            if (args.length < 2) {
                player.sendMessage(msg().get("gift.usage", "label", label));
                return;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null || !target.isOnline()) {
                player.sendMessage(msg().get("gift.offline", "player", args[1]));
                return;
            }
            if (target.getUniqueId().equals(player.getUniqueId())) {
                player.sendMessage(msg().get("gift.self"));
                return;
            }
            ItemStack held = player.getInventory().getItemInMainHand();
            if (held == null || held.getType() == Material.AIR || held.getAmount() <= 0) {
                player.sendMessage(msg().get("gift.hold-item"));
                return;
            }
            int amount = held.getAmount();
            if (args.length >= 3) {
                try {
                    amount = Integer.parseInt(args[2]);
                } catch (NumberFormatException ex) {
                    player.sendMessage(msg().get("gift.usage", "label", label));
                    return;
                }
                if (amount < 1 || amount > held.getAmount()) {
                    player.sendMessage(msg().get("gift.invalid-amount", "max", String.valueOf(held.getAmount())));
                    return;
                }
            }
            ItemStack stack = held.clone();
            stack.setAmount(amount);
            if (!settings.requireConfirm()) {
                complete(player, new PendingGift(target.getUniqueId(), stack, Long.MAX_VALUE));
                return;
            }
            pending.put(player.getUniqueId(), new PendingGift(target.getUniqueId(), stack,
                    System.currentTimeMillis() + settings.confirmSeconds() * 1000L));
            player.sendMessage(msg().get("gift.confirm", "item", WatchlistService.describe(stack),
                    "player", target.getName(), "label", label, "seconds", String.valueOf(settings.confirmSeconds())));
        }

        private void complete(Player sender, PendingGift gift) {
            Player target = Bukkit.getPlayer(gift.recipient());
            if (target == null || !target.isOnline()) {
                sender.sendMessage(msg().get("gift.offline", "player", "?"));
                return;
            }
            ItemStack stack = gift.item();
            // Re-check the sender still holds the items: the inventory may have changed since the command.
            if (!sender.getInventory().containsAtLeast(stack, stack.getAmount())) {
                sender.sendMessage(msg().get("gift.missing"));
                return;
            }
            AuctionGiftEvent event = new AuctionGiftEvent(sender, target, stack);
            Bukkit.getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                sender.sendMessage(msg().get("gift.cancelled"));
                return;
            }
            // Take the items first so a failure can never create items from nothing.
            if (!sender.getInventory().removeItem(stack.clone()).isEmpty()) {
                sender.sendMessage(msg().get("gift.missing"));
                return;
            }
            String description = WatchlistService.describe(stack);
            UUID recipientId = target.getUniqueId();
            Scheduler.runOwned(target, () -> {
                Map<Integer, ItemStack> leftover = target.getInventory().addItem(stack.clone());
                if (!leftover.isEmpty()) {
                    leftover.values().forEach(rest -> claims.storeReturnItem(recipientId, rest, pendingReturns));
                    persistReturns.run();
                    target.sendMessage(msg().get("gift.stored"));
                }
                target.sendMessage(msg().get("gift.received", "item", description, "player", sender.getName()));
            }, () -> {
                claims.storeReturnItem(recipientId, stack.clone(), pendingReturns);
                persistReturns.run();
            });
            sender.sendMessage(msg().get("gift.sent", "item", description, "player", target.getName()));
            market.auditLog().log("GIFT", "from", sender.getName() + "/" + sender.getUniqueId(),
                    "to", target.getName() + "/" + recipientId, "item", description);
        }

        @Override
        public List<String> complete(Player player, String[] args) {
            if (args.length != 2) {
                return List.of();
            }
            List<String> out = new ArrayList<>(List.of("confirm"));
            String prefix = args[1].toLowerCase(java.util.Locale.ROOT);
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(java.util.Locale.ROOT).startsWith(prefix)) {
                    out.add(p.getName());
                }
            }
            return out;
        }
    }

    // ------------------------------------------------------------------ /auction feature

    private final class Feature implements AuctionSubcommand {
        @Override
        public String name() {
            return "feature";
        }

        @Override
        public String permission() {
            return "ezauction.auction.feature";
        }

        @Override
        public void execute(Player player, String label, String[] args) {
            FeaturedService featured = market.featured();
            if (!featured.enabled()) {
                player.sendMessage(msg().get("featured.disabled"));
                return;
            }
            if (!player.hasPermission(permission())) {
                player.sendMessage(msg().get("no-permission"));
                return;
            }
            long now = System.currentTimeMillis();
            List<AuctionListing> own = new ArrayList<>();
            for (AuctionListing listing : market.activeListings()) {
                if (listing.sellerId().equals(player.getUniqueId()) && !listing.isTeamListing()
                        && listing.expiryEpochMillis() > now) {
                    own.add(listing);
                }
            }
            own.sort(Comparator.comparingLong(AuctionListing::expiryEpochMillis));
            if (own.isEmpty()) {
                player.sendMessage(msg().get("featured.none"));
                return;
            }
            if (args.length < 2) {
                player.sendMessage(msg().get("featured.header", "price", market.formatCurrency(featured.price()),
                        "hours", String.valueOf(featured.durationHours())));
                for (int i = 0; i < own.size(); i++) {
                    AuctionListing l = own.get(i);
                    player.sendMessage(msg().get(featured.isFeatured(l.id()) ? "featured.line-active" : "featured.line",
                            "number", String.valueOf(i + 1), "item", WatchlistService.describe(l.item()),
                            "price", market.formatCurrency(l.price())));
                }
                player.sendMessage(msg().get("featured.hint", "label", label));
                return;
            }
            int index;
            try {
                index = Integer.parseInt(args[1]) - 1;
            } catch (NumberFormatException ex) {
                player.sendMessage(msg().get("featured.usage", "label", label));
                return;
            }
            if (index < 0 || index >= own.size()) {
                player.sendMessage(msg().get("featured.invalid", "max", String.valueOf(own.size())));
                return;
            }
            AuctionListing listing = own.get(index);
            if (featured.isFeatured(listing.id())) {
                player.sendMessage(msg().get("featured.already"));
                return;
            }
            if (featured.activeCount() >= market.configuration().featured().maxActive()) {
                player.sendMessage(msg().get("featured.limit"));
                return;
            }
            double fee = featured.price();
            if (fee > 0) {
                AuctionOperationResult paid = transactions.withdrawBuyer(player, fee);
                if (!paid.success()) {
                    player.sendMessage(paid.message().isEmpty() ? msg().get("featured.cannot-pay") : paid.message());
                    return;
                }
            }
            if (featured.feature(listing.id()) != FeaturedService.Result.OK) {
                if (fee > 0) {
                    transactions.refundBuyer(player, fee);
                }
                player.sendMessage(msg().get("featured.limit"));
                return;
            }
            player.sendMessage(msg().get("featured.done", "item", WatchlistService.describe(listing.item()),
                    "price", market.formatCurrency(fee), "hours", String.valueOf(featured.durationHours())));
            market.auditLog().log("FEATURED", "id", listing.id(), "seller", player.getName() + "/" + player.getUniqueId(),
                    "fee", String.valueOf(fee));
        }

        @Override
        public List<String> complete(Player player, String[] args) {
            return List.of();
        }
    }
}
