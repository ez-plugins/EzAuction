package com.skyblockexp.ezauction.harness;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.command.PluginCommand;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Every registered command with its subcommands, run by an operator, a bare player and the console. */
class CommandFlowTest {

    private static final List<String> COMMANDS = List.of(
            "auction", "auction bogus", "auction sell", "auction sell abc", "auction sell -5", "auction sell 1",
            "auction sell 100", "auction sell 1.5k 1h", "auction sell 100 nonsense", "auction live",
            "auction order", "auction order abc", "auction order -1", "auction order 1", "auction order 100 0",
            "auction order 100 abc", "auction order 100 500", "auction order 100 2 1h", "auction cancel",
            "auction cancel nope", "auction history", "auction history buy", "auction history sell",
            "auction history Other", "auction history Nobody", "auction claim", "auction search",
            "auction search diamond", "auction team", "auction team sell", "auction team sell 100",
            "auction price", "auction price diamond", "auction price nothing", "auction watch",
            "auction watch list", "auction watch add diamond", "auction watch add diamond",
            "auction watch toggle diamond", "auction watch add nothing", "auction watch remove diamond",
            "auction watch remove diamond", "auction timed", "auction timed list", "auction timed sell",
            "auction timed sell abc", "auction timed sell 10 1h", "auction timed sell 10 bogus",
            "auction timed bid", "auction timed bid nope 10", "auction timed cancel", "auction timed cancel nope",
            "auction timed bogus", "auction feature", "auction feature nope", "auction gift",
            "auction gift Other", "auction gift Nobody", "auction relist", "auction relist confirm",
            "auction relist 1", "auction stats", "auction stats Other", "auction stats Nobody",
            "auction top", "auction top sales", "auction inspect", "auction inspect Other",
            "auction inspect Nobody", "auction audit", "auction audit 5", "auction reload",
            "liveauction", "liveauction sell", "liveauction cancel", "liveauction cancel nope",
            "liveauction bogus", "orders", "order", "auctiondiscord", "auctiondiscord status",
            "auctiondiscord set", "auctiondiscord set channel 123", "auctiondiscord enable",
            "auctiondiscord disable", "auctiondiscord test", "auctiondiscord test hello", "auctiondiscord bogus",
            "auctionhologram", "auctionhologram bogus", "auctionhologram active_listings",
            "auctionhologram active_orders", "auctionhologram highest_listing",
            "auctionhologram best_buy_order", "auctionhologram next_expiring", "auctionhologram list",
            "auctionhologram list 5", "auctionhologram list abc", "auctionhologram list --untagged",
            "auctionhologram clear", "auctionhologram clearall", "auctionhologram clearall confirm",
            "auctionhologram clear 500 --untagged", "auctionhologram clearall 5 --untagged",
            "auctionhistory", "auctionhistory Other", "auctionhistory Nobody", "bid", "bid abc", "bid 100",
            "bid select", "bid select nope", "bid leave", "bid notify", "bid notify on", "bid notify off",
            "bid notify display", "bid notify display ACTION_BAR BOSS_BAR", "bid mutechat", "bid mutechat on",
            "bid mutechat off", "bid bogus");

    private PluginHarness h;
    private PlayerMock admin;

    @BeforeEach
    void setUp() {
        h = new PluginHarness();
        admin = h.player("Admin");
        h.player("Other");
    }

    @AfterEach
    void tearDown() {
        h.close();
    }

    @Test
    void operatorCanRunEveryCommand() {
        for (String command : COMMANDS) {
            h.hold(admin, Material.DIAMOND, 16);
            assertDoesNotThrow(() -> h.run(admin, command), command);
            admin.closeInventory();
        }
        // again with an empty hand, which takes the "hold an item" branches
        admin.getInventory().clear();
        for (String command : COMMANDS) {
            assertDoesNotThrow(() -> h.run(admin, command), command);
            admin.closeInventory();
        }
    }

    @Test
    void playerWithoutPermissionsIsRefused() {
        PlayerMock nobody = h.server.addPlayer("NoPerms");
        var plugin = h.plugin;
        for (var permission : plugin.getDescription().getPermissions()) {
            nobody.addAttachment(plugin, permission.getName(), false);
        }
        for (String permission : List.of("ezauction.use", "ezauction.auction", "ezauction.auction.sell",
                "ezauction.auction.order", "ezauction.auction.search", "ezauction.auction.live",
                "ezauction.auction.live.sell", "ezauction.auction.history", "ezauction.auction.team",
                "ezauction.auction.claim", "ezauction.bid", "ezauction.hologram", "ezauction.discord")) {
            nobody.addAttachment(plugin, permission, false);
        }
        for (String command : COMMANDS) {
            assertDoesNotThrow(() -> h.run(nobody, command), command);
        }
        assertTrue(h.economy.balance(nobody.getUniqueId()) == 0.0D);
    }

    @Test
    void consoleCanRunEveryCommandWithoutErrors() {
        for (String command : COMMANDS) {
            assertDoesNotThrow(() -> h.server.dispatchCommand(h.server.getConsoleSender(), command), command);
            h.tick();
        }
    }

    @Test
    void tabCompletionNeverFails() {
        List<String> prefixes = List.of("", "a", "sell", "order", "cancel", "history", "team", "timed", "watch",
                "price", "gift", "inspect", "stats", "top", "notify", "mutechat", "select", "list", "clear",
                "clearall", "bogus");
        h.hold(admin, Material.DIAMOND, 4);
        h.run(admin, "auction sell 100");
        h.run(admin, "auction order 100 1");
        h.run(admin, "auction timed sell 10 1h");
        for (String name : h.plugin.getDescription().getCommands().keySet()) {
            PluginCommand command = h.plugin.getCommand(name);
            var completer = command.getTabCompleter();
            if (completer == null) {
                continue;
            }
            for (String first : prefixes) {
                for (String second : prefixes) {
                    for (String[] args : List.of(new String[] {first}, new String[] {first, second},
                            new String[] {first, second, ""}, new String[] {first, second, "", ""})) {
                        assertDoesNotThrow(() -> completer.onTabComplete(admin, command, name, args),
                                name + " " + String.join(" ", args));
                    }
                }
            }
        }
    }
}
