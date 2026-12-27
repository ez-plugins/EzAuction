package com.skyblockexp.ezauction.command;

import com.skyblockexp.ezauction.config.OrdersOnlyConfig;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

/**
 * Wraps a command that does not concern buy orders and switches it off while orders-only mode is enabled.
 */
public final class OrdersOnlyGate implements CommandExecutor, TabCompleter {

    private final CommandExecutor executor;
    private final TabCompleter completer;
    private final String disabledMessage;

    public <T extends CommandExecutor & TabCompleter> OrdersOnlyGate(T command, String disabledMessage) {
        this.executor = Objects.requireNonNull(command, "command");
        this.completer = command;
        this.disabledMessage = Objects.requireNonNull(disabledMessage, "disabledMessage");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (OrdersOnlyConfig.isOrdersOnlyMode()) {
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&', disabledMessage));
            return true;
        }
        return executor.onCommand(sender, command, label, args);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return OrdersOnlyConfig.isOrdersOnlyMode()
                ? Collections.emptyList()
                : completer.onTabComplete(sender, command, alias, args);
    }
}
