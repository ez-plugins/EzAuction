package com.skyblockexp.ezauction.command;

import java.util.List;
import org.bukkit.entity.Player;

/**
 * Extension point for {@code /auction <name> ...} subcommands that live outside {@link AuctionCommand}
 * (watchlist, price lookups, timed auctions). Register with {@link AuctionCommand#registerSubcommand}.
 */
public interface AuctionSubcommand {

    /** Lower-case subcommand name, e.g. {@code watch}. */
    String name();

    /** Permission required to see the subcommand in tab completion; {@code null} for none. */
    default String permission() {
        return null;
    }

    /**
     * Runs the subcommand.
     *
     * @param args the full argument array; {@code args[0]} is the subcommand name
     */
    void execute(Player player, String label, String[] args);

    /** Tab completions for the argument at {@code args.length - 1}; {@code args[0]} is the subcommand name. */
    default List<String> complete(Player player, String[] args) {
        return List.of();
    }
}
