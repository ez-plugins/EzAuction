package com.skyblockexp.ezauction.command;

import com.skyblockexp.ezauction.gui.menu.AuctionOrderMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import java.util.Collections;
import java.util.List;

/**
 * Handles the /order command to place a new order.
 */
public class OrderCommand implements CommandExecutor, TabCompleter {
    private final AuctionOrderMenu auctionOrderMenu;

    private final AuctionCommand auctionCommand;

    public OrderCommand(AuctionOrderMenu auctionOrderMenu, AuctionCommand auctionCommand) {
        this.auctionOrderMenu = auctionOrderMenu;
        this.auctionCommand = auctionCommand;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        if (args.length < 2) {
            auctionOrderMenu.openOrderMenu(player);
            return true;
        }
        // "/order <price> <quantity> [duration]" is short for "/auction order ...".
        String[] orderArgs = new String[args.length + 1];
        orderArgs[0] = "order";
        System.arraycopy(args, 0, orderArgs, 1, args.length);
        auctionCommand.handleOrder(player, label, orderArgs);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return Collections.emptyList();
    }
}
