package com.skyblockexp.ezauction.market.timed;

import com.skyblockexp.ezauction.compat.Scheduler;
import com.skyblockexp.ezauction.market.MarketMessages;
import com.skyblockexp.ezauction.model.AuctionOperationResult;
import com.skyblockexp.ezauction.util.EconomyUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleFunction;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Chest menu for timed auctions. Every action is a plain left-click on a labelled button so it also
 * works for Bedrock players (who cannot right-click or shift-click in chest menus).
 */
public final class TimedAuctionMenu implements Listener {

    private static final int PAGE_SIZE = 45;

    private enum Type { LIST, CONFIRM }

    private enum Action { OPEN_CONFIRM, BID, CANCEL_AUCTION, PREV, NEXT, CLOSE, BACK, BACK_TO_BROWSER }

    private record Target(Action action, String auctionId, double amount) {}

    private static final class Holder implements InventoryHolder {
        final Type type;
        final int page;
        final Map<Integer, Target> targets = new HashMap<>();
        Inventory inventory;

        Holder(Type type, int page) {
            this.type = type;
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final JavaPlugin plugin;
    private final TimedAuctionService service;
    private final MarketMessages messages;
    private final DoubleFunction<String> currency;
    private final Consumer<Player> backToBrowser;

    public TimedAuctionMenu(JavaPlugin plugin, TimedAuctionService service, MarketMessages messages,
            DoubleFunction<String> currency, Consumer<Player> backToBrowser) {
        this.plugin = plugin;
        this.service = service;
        this.messages = messages;
        this.currency = currency;
        this.backToBrowser = backToBrowser;
    }

    // ------------------------------------------------------------------ building

    public void open(Player player) {
        open(player, 0);
    }

    public void open(Player player, int requestedPage) {
        List<TimedAuction> active = service.active();
        int pages = Math.max(1, (int) Math.ceil(active.size() / (double) PAGE_SIZE));
        int page = Math.max(0, Math.min(requestedPage, pages - 1));
        Holder holder = new Holder(Type.LIST, page);
        Inventory inv = Bukkit.createInventory(holder, 54,
                messages.get("timed.gui.title", "page", String.valueOf(page + 1), "pages", String.valueOf(pages)));
        holder.inventory = inv;
        long now = System.currentTimeMillis();
        int start = page * PAGE_SIZE;
        for (int i = start; i < Math.min(active.size(), start + PAGE_SIZE); i++) {
            TimedAuction auction = active.get(i);
            int slot = i - start;
            inv.setItem(slot, icon(auction, player, now));
            holder.targets.put(slot, new Target(Action.OPEN_CONFIRM, auction.id(), 0));
        }
        if (active.isEmpty()) {
            inv.setItem(22, button(Material.BARRIER, messages.get("timed.gui.empty-title"),
                    List.of(messages.get("timed.gui.empty-lore"))));
        }
        if (page > 0) {
            put(inv, holder, 45, Material.ARROW, messages.get("timed.gui.previous"), List.of(), Action.PREV, null, 0);
        }
        put(inv, holder, 48, Material.OAK_DOOR, messages.get("timed.gui.back"),
                List.of(messages.get("timed.gui.back-lore")), Action.BACK_TO_BROWSER, null, 0);
        put(inv, holder, 49, Material.BARRIER, messages.get("timed.gui.close"), List.of(), Action.CLOSE, null, 0);
        inv.setItem(50, button(Material.BOOK, messages.get("timed.gui.info-title"),
                List.of(messages.get("timed.gui.info-1"), messages.get("timed.gui.info-2"))));
        if (page < pages - 1) {
            put(inv, holder, 53, Material.ARROW, messages.get("timed.gui.next"), List.of(), Action.NEXT, null, 0);
        }
        player.openInventory(inv);
    }

    private void openConfirm(Player player, TimedAuction auction, int returnPage) {
        Holder holder = new Holder(Type.CONFIRM, returnPage);
        Inventory inv = Bukkit.createInventory(holder, 27, messages.get("timed.gui.confirm-title"));
        holder.inventory = inv;
        ItemStack filler = button(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < 27; i++) {
            inv.setItem(i, filler);
        }
        inv.setItem(13, icon(auction, player, System.currentTimeMillis()));
        if (auction.sellerId().equals(player.getUniqueId())) {
            if (auction.hasBids()) {
                inv.setItem(11, button(Material.RED_CONCRETE, messages.get("timed.gui.cannot-cancel"),
                        List.of(messages.get("timed.gui.cannot-cancel-lore"))));
            } else {
                put(inv, holder, 11, Material.RED_CONCRETE, messages.get("timed.gui.cancel-auction"),
                        List.of(messages.get("timed.gui.cancel-auction-lore")), Action.CANCEL_AUCTION, auction.id(), 0);
            }
        } else {
            double min = service.minimumNextBid(auction);
            double higher = EconomyUtils.normalizeCurrency(Math.max(min + service.settings().minIncrementFlat(),
                    Math.ceil(min * 1.10D)));
            put(inv, holder, 10, Material.LIME_CONCRETE, messages.get("timed.gui.bid-min", "amount", currency.apply(min)),
                    List.of(messages.get("timed.gui.bid-lore")), Action.BID, auction.id(), min);
            put(inv, holder, 11, Material.EMERALD_BLOCK, messages.get("timed.gui.bid-higher", "amount", currency.apply(higher)),
                    List.of(messages.get("timed.gui.bid-lore")), Action.BID, auction.id(), higher);
            inv.setItem(12, button(Material.PAPER, messages.get("timed.gui.custom-title"),
                    List.of(messages.get("timed.gui.custom-lore", "id", auction.id()))));
        }
        put(inv, holder, 16, Material.ARROW, messages.get("timed.gui.back"), List.of(), Action.BACK, null, 0);
        player.openInventory(inv);
    }

    private ItemStack icon(TimedAuction auction, Player viewer, long now) {
        ItemStack icon = auction.item();
        ItemMeta meta = icon.getItemMeta();
        if (meta == null) {
            return icon;
        }
        List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        if (!lore.isEmpty()) {
            lore.add(" ");
        }
        lore.add(messages.get("timed.gui.seller", "player", auction.sellerName()));
        if (auction.hasBids()) {
            lore.add(messages.get("timed.gui.current-bid", "amount", currency.apply(auction.highestBid())));
            lore.add(messages.get("timed.gui.top-bidder", "player", auction.highestBidderName(),
                    "bids", String.valueOf(auction.bidCount())));
        } else {
            lore.add(messages.get("timed.gui.starting-bid", "amount", currency.apply(auction.startingBid())));
        }
        lore.add(messages.get("timed.gui.time-left", "time", TimedAuctionService.formatRemaining(auction.endMillis() - now)));
        lore.add(" ");
        if (auction.sellerId().equals(viewer.getUniqueId())) {
            lore.add(messages.get("timed.gui.click-manage"));
        } else {
            lore.add(messages.get("timed.gui.min-next", "amount", currency.apply(service.minimumNextBid(auction))));
            lore.add(messages.get("timed.gui.click-bid"));
        }
        lore.add(messages.get("timed.gui.id", "id", auction.id()));
        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        icon.setItemMeta(meta);
        return icon;
    }

    private void put(Inventory inv, Holder holder, int slot, Material material, String name, List<String> lore,
            Action action, String auctionId, double amount) {
        inv.setItem(slot, button(material, name, lore));
        holder.targets.put(slot, new Target(action, auctionId, amount));
    }

    private static ItemStack button(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    // ------------------------------------------------------------------ events

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != top) {
            return;
        }
        Target target = holder.targets.get(event.getSlot());
        if (target == null) {
            return;
        }
        Scheduler.runFor(plugin, player, () -> handle(player, holder, target));
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Holder) {
            event.setCancelled(true);
        }
    }

    private void handle(Player player, Holder holder, Target target) {
        switch (target.action()) {
            case PREV -> open(player, holder.page - 1);
            case NEXT -> open(player, holder.page + 1);
            case CLOSE -> player.closeInventory();
            case BACK -> open(player, holder.page);
            case BACK_TO_BROWSER -> {
                player.closeInventory();
                backToBrowser.accept(player);
            }
            case OPEN_CONFIRM -> {
                TimedAuction auction = service.find(target.auctionId());
                if (auction == null) {
                    player.sendMessage(messages.get("timed.not-found"));
                    open(player, holder.page);
                } else {
                    openConfirm(player, auction, holder.page);
                }
            }
            case BID -> {
                AuctionOperationResult result = service.bid(player, target.auctionId(), target.amount());
                player.sendMessage(result.message());
                open(player, holder.page);
            }
            case CANCEL_AUCTION -> {
                AuctionOperationResult result = service.cancel(player.getUniqueId(), target.auctionId(), false);
                player.sendMessage(result.message());
                open(player, holder.page);
            }
        }
    }
}
