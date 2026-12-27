package com.skyblockexp.ezauction.command;

import com.skyblockexp.ezauction.config.OrdersOnlyConfig;
import com.skyblockexp.ezauction.gui.menu.AuctionMenu;
import com.skyblockexp.ezauction.gui.menu.AuctionOrderMenu;
import com.skyblockexp.ezauction.gui.view.BrowserView;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import java.util.Collections;
import java.util.List;

/**
 * Handles the /orders command. In orders-only mode it opens the browser's order view, the menu where orders
 * can be fulfilled and cancelled; otherwise it opens the order overview.
 */
public class OrdersCommand implements CommandExecutor, TabCompleter {
    private final AuctionOrderMenu auctionOrderMenu;

    private final AuctionMenu auctionMenu;

    public OrdersCommand(AuctionOrderMenu auctionOrderMenu, AuctionMenu auctionMenu) {
        this.auctionOrderMenu = auctionOrderMenu;
        this.auctionMenu = auctionMenu;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        if (OrdersOnlyConfig.isOrdersOnlyMode() && player.hasPermission("ezauction.auction.order")) {
            auctionMenu.openBrowser(player, BrowserView.ORDERS, 0);
            return true;
        }
        // Also reports a missing permission.
        auctionOrderMenu.openAllOrdersOverview(player);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return Collections.emptyList();
    }
}
