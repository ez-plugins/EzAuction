package com.skyblockexp.ezauction.market;

import com.skyblockexp.ezauction.command.AuctionSubcommand;
import com.skyblockexp.ezauction.market.timed.TimedAuction;
import com.skyblockexp.ezauction.market.timed.TimedAuctionService;
import com.skyblockexp.ezauction.model.AuctionOperationResult;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Builds the {@code /auction watch}, {@code /auction price} and {@code /auction timed} subcommands.
 * Everything a menu can do is also available here, because Bedrock (Geyser) players cannot use
 * right-click, shift-click or middle-click inside chest menus.
 */
public final class MarketSubcommands {

    private final MarketService market;
    private final Consumer<Player> openTimedMenu;

    public MarketSubcommands(MarketService market, Consumer<Player> openTimedMenu) {
        this.market = market;
        this.openTimedMenu = openTimedMenu;
    }

    public List<AuctionSubcommand> all() {
        List<AuctionSubcommand> list = new ArrayList<>();
        list.add(new Watch());
        list.add(new Price());
        list.add(new Timed());
        return list;
    }

    private MarketMessages msg() {
        return market.messages();
    }

    private static Material materialFromArg(String raw) {
        return raw == null ? null : Material.matchMaterial(raw.trim().toUpperCase(Locale.ROOT));
    }

    private static List<String> materialNames(String prefix) {
        List<String> out = new ArrayList<>();
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        for (Material m : Material.values()) {
            if (!m.isLegacy() && m.isItem() && m.name().toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(m.name().toLowerCase(Locale.ROOT));
                if (out.size() >= 40) {
                    break;
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ /auction watch

    private final class Watch implements AuctionSubcommand {
        @Override
        public String name() {
            return "watch";
        }

        @Override
        public String permission() {
            return "ezauction.auction.watch";
        }

        @Override
        public void execute(Player player, String label, String[] args) {
            WatchlistService watchlist = market.watchlist();
            if (!watchlist.enabled()) {
                player.sendMessage(msg().get("watch.disabled"));
                return;
            }
            if (!player.hasPermission(permission())) {
                player.sendMessage(msg().get("no-permission"));
                return;
            }
            String action = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "toggle";
            if (action.equals("list")) {
                list(player, watchlist);
                return;
            }
            Material material = args.length > 2 ? materialFromArg(args[2]) : heldMaterial(player);
            if (args.length > 2 && material == null) {
                player.sendMessage(msg().get("watch.unknown-item", "item", args[2]));
                return;
            }
            if (material == null) {
                // No item in hand and no argument: show the list instead of an error.
                list(player, watchlist);
                return;
            }
            String name = WatchlistService.friendly(material);
            switch (action) {
                case "add" -> reportAdd(player, watchlist, material, name);
                case "remove" -> player.sendMessage(watchlist.remove(player.getUniqueId(), material)
                        ? msg().get("watch.removed", "item", name)
                        : msg().get("watch.not-watching", "item", name));
                case "toggle" -> {
                    if (watchlist.isWatching(player.getUniqueId(), material)) {
                        watchlist.remove(player.getUniqueId(), material);
                        player.sendMessage(msg().get("watch.removed", "item", name));
                    } else {
                        reportAdd(player, watchlist, material, name);
                    }
                }
                default -> player.sendMessage(msg().get("watch.usage", "label", label));
            }
        }

        private void reportAdd(Player player, WatchlistService watchlist, Material material, String name) {
            switch (watchlist.add(player.getUniqueId(), material)) {
                case ADDED -> player.sendMessage(msg().get("watch.added", "item", name));
                case ALREADY_WATCHING -> player.sendMessage(msg().get("watch.already", "item", name));
                case LIMIT_REACHED -> player.sendMessage(msg().get("watch.limit", "max", String.valueOf(watchlist.maxEntries())));
            }
        }

        private void list(Player player, WatchlistService watchlist) {
            List<Material> items = watchlist.list(player.getUniqueId());
            if (items.isEmpty()) {
                player.sendMessage(msg().get("watch.empty"));
                return;
            }
            player.sendMessage(msg().get("watch.list-header", "count", String.valueOf(items.size()),
                    "max", String.valueOf(watchlist.maxEntries())));
            StringBuilder line = new StringBuilder();
            for (Material m : items) {
                if (line.length() > 0) {
                    line.append("&7, ");
                }
                line.append("&b").append(WatchlistService.friendly(m));
            }
            player.sendMessage(org.bukkit.ChatColor.translateAlternateColorCodes('&', line.toString()));
        }

        @Override
        public List<String> complete(Player player, String[] args) {
            if (args.length == 2) {
                return List.of("add", "remove", "list", "toggle");
            }
            if (args.length == 3 && args[1].equalsIgnoreCase("remove")) {
                List<String> names = new ArrayList<>();
                market.watchlist().list(player.getUniqueId()).forEach(m -> names.add(m.name().toLowerCase(Locale.ROOT)));
                return names;
            }
            if (args.length == 3 && args[1].equalsIgnoreCase("add")) {
                return materialNames(args[2]);
            }
            return List.of();
        }
    }

    private static Material heldMaterial(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        return hand == null || hand.getType() == Material.AIR ? null : hand.getType();
    }

    // ------------------------------------------------------------------ /auction price

    private final class Price implements AuctionSubcommand {
        @Override
        public String name() {
            return "price";
        }

        @Override
        public void execute(Player player, String label, String[] args) {
            if (!market.priceHistory().enabled()) {
                player.sendMessage(msg().get("price.disabled"));
                return;
            }
            ItemStack item;
            if (args.length > 1) {
                Material material = materialFromArg(args[1]);
                if (material == null || !material.isItem()) {
                    player.sendMessage(msg().get("watch.unknown-item", "item", args[1]));
                    return;
                }
                item = new ItemStack(material);
            } else {
                item = player.getInventory().getItemInMainHand();
                if (item == null || item.getType() == Material.AIR) {
                    player.sendMessage(msg().get("price.hold-item", "label", label));
                    return;
                }
            }
            player.sendMessage(msg().get("price.header", "item", WatchlistService.friendly(item.getType())));
            List<String> lines = market.sellPriceLore(item, 1);
            for (String line : lines) {
                player.sendMessage(line);
            }
        }

        @Override
        public List<String> complete(Player player, String[] args) {
            return args.length == 2 ? materialNames(args[1]) : List.of();
        }
    }

    // ------------------------------------------------------------------ /auction timed

    private final class Timed implements AuctionSubcommand {
        @Override
        public String name() {
            return "timed";
        }

        @Override
        public String permission() {
            return "ezauction.auction.timed";
        }

        @Override
        public void execute(Player player, String label, String[] args) {
            TimedAuctionService timed = market.timedAuctions();
            if (timed == null || !timed.enabled()) {
                player.sendMessage(msg().get("timed.disabled"));
                return;
            }
            if (!player.hasPermission(permission())) {
                player.sendMessage(msg().get("no-permission"));
                return;
            }
            String action = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "menu";
            switch (action) {
                case "menu", "browse" -> openTimedMenu.accept(player);
                case "list" -> list(player, timed);
                case "sell" -> sell(player, label, args, timed);
                case "bid" -> bid(player, label, args, timed);
                case "cancel" -> {
                    if (args.length < 3) {
                        player.sendMessage(msg().get("timed.usage-cancel", "label", label));
                        return;
                    }
                    AuctionOperationResult result = timed.cancel(player.getUniqueId(), args[2],
                            player.hasPermission("ezauction.auction.timed.admin"));
                    player.sendMessage(result.message());
                }
                default -> player.sendMessage(msg().get("timed.usage", "label", label));
            }
        }

        private void sell(Player player, String label, String[] args, TimedAuctionService timed) {
            if (!player.hasPermission("ezauction.auction.timed.sell")) {
                player.sendMessage(msg().get("no-permission"));
                return;
            }
            if (args.length < 3) {
                player.sendMessage(msg().get("timed.usage-sell", "label", label));
                return;
            }
            Double price = parseAmount(args[2]);
            if (price == null) {
                player.sendMessage(msg().get("timed.invalid-amount"));
                return;
            }
            Duration duration = Duration.ofMinutes(timed.settings().defaultDurationMinutes());
            if (args.length > 3) {
                Duration parsed = parseDuration(args[3]);
                if (parsed == null) {
                    player.sendMessage(msg().get("timed.invalid-duration"));
                    return;
                }
                duration = parsed;
            }
            ItemStack hand = player.getInventory().getItemInMainHand();
            player.sendMessage(timed.create(player, hand, price, duration).message());
        }

        private void bid(Player player, String label, String[] args, TimedAuctionService timed) {
            if (args.length < 3) {
                player.sendMessage(msg().get("timed.usage-bid", "label", label));
                return;
            }
            TimedAuction auction = timed.find(args[2]);
            Double amount = args.length > 3 ? parseAmount(args[3])
                    : auction != null ? Double.valueOf(timed.minimumNextBid(auction)) : null;
            if (amount == null) {
                player.sendMessage(msg().get("timed.invalid-amount"));
                return;
            }
            player.sendMessage(timed.bid(player, args[2], amount).message());
        }

        private void list(Player player, TimedAuctionService timed) {
            List<TimedAuction> active = timed.active();
            if (active.isEmpty()) {
                player.sendMessage(msg().get("timed.none"));
                return;
            }
            player.sendMessage(msg().get("timed.list-header", "count", String.valueOf(active.size())));
            long now = System.currentTimeMillis();
            for (TimedAuction a : active) {
                player.sendMessage(msg().get("timed.list-entry", "id", a.id(),
                        "item", TimedAuctionService.describe(a.item()),
                        "price", market.formatCurrency(a.currentPrice()),
                        "time", TimedAuctionService.formatRemaining(a.endMillis() - now)));
            }
        }

        @Override
        public List<String> complete(Player player, String[] args) {
            TimedAuctionService timed = market.timedAuctions();
            if (args.length == 2) {
                return List.of("menu", "list", "sell", "bid", "cancel");
            }
            if (args.length == 3 && timed != null && (args[1].equalsIgnoreCase("bid") || args[1].equalsIgnoreCase("cancel"))) {
                List<String> ids = new ArrayList<>();
                for (TimedAuction a : timed.active()) {
                    if (args[1].equalsIgnoreCase("bid") || a.sellerId().equals(player.getUniqueId())) {
                        ids.add(a.id());
                    }
                }
                return ids;
            }
            if (args.length == 3 && args[1].equalsIgnoreCase("sell")) {
                return List.of("100", "1000", "5000");
            }
            if (args.length == 4 && args[1].equalsIgnoreCase("sell")) {
                return List.of("30m", "1h", "6h", "12h", "24h", "2d");
            }
            return List.of();
        }
    }

    static Double parseAmount(String raw) {
        try {
            double value = Double.parseDouble(raw.replace(",", "."));
            return Double.isFinite(value) && value > 0 ? value : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** Accepts {@code 90} (minutes), {@code 30m}, {@code 6h} and {@code 2d}. */
    static Duration parseDuration(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String text = raw.trim().toLowerCase(Locale.ROOT);
        char unit = text.charAt(text.length() - 1);
        String digits = Character.isDigit(unit) ? text : text.substring(0, text.length() - 1);
        try {
            long value = Long.parseLong(digits);
            if (value <= 0) {
                return null;
            }
            return switch (unit) {
                case 'd' -> Duration.ofDays(value);
                case 'h' -> Duration.ofHours(value);
                case 'm' -> Duration.ofMinutes(value);
                default -> Character.isDigit(unit) ? Duration.ofMinutes(value) : null;
            };
        } catch (NumberFormatException | ArithmeticException ex) {
            return null;
        }
    }
}
