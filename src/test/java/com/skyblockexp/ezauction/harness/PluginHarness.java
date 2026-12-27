package com.skyblockexp.ezauction.harness;

import com.skyblockexp.ezauction.EzAuctionPlugin;
import com.skyblockexp.ezauction.live.LiveAuctionService;
import com.skyblockexp.ezauction.service.AuctionManager;
import java.util.ArrayList;
import java.util.List;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Boots the real plugin on a mock server so tests can drive it through commands and menus. */
public final class PluginHarness implements AutoCloseable {

    public final ServerMock server;
    public final FakeEconomy economy = new FakeEconomy();
    public final EzAuctionPlugin plugin;

    public PluginHarness() {
        if (MockBukkit.isMocked()) {
            MockBukkit.unmock();
        }
        server = MockBukkit.mock();
        server.addSimpleWorld("world");
        JavaPlugin vault = MockBukkit.createMockPlugin("Vault");
        server.getServicesManager().register(Economy.class, economy.vault, vault, ServicePriority.Normal);
        plugin = MockBukkit.load(EzAuctionPlugin.class);
    }

    /** The services behind the running plugin. */
    public <T> T service(String name, Class<T> type) {
        try {
            var registry = plugin.getRegistry();
            var holder = registry.getClass().getDeclaredField("serviceResult");
            holder.setAccessible(true);
            Object result = holder.get(registry);
            return type.cast(result.getClass().getField(name).get(result));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    public AuctionManager auctions() {
        return service("auctionManager", AuctionManager.class);
    }

    public LiveAuctionService live() {
        return service("liveAuctionService", LiveAuctionService.class);
    }

    /** A player holding every permission, with some money. */
    public PlayerMock player(String name) {
        // MockBukkit does not implement block targeting, which hologram placement needs.
        PlayerMock player = new PlayerMock(server, name) {
            @Override
            public org.bukkit.block.Block getTargetBlockExact(int distance) {
                return getLocation().clone().add(2, 0, 0).getBlock();
            }
        };
        server.addPlayer(player);
        player.setOp(true);
        economy.balances.put(player.getUniqueId(), 100_000.0D);
        return player;
    }

    public void hold(PlayerMock player, Material material, int amount) {
        player.getInventory().setItemInMainHand(new ItemStack(material, amount));
    }

    public void run(PlayerMock player, String commandLine) {
        player.performCommand(commandLine);
        tick();
    }

    public void tick() {
        server.getScheduler().performTicks(3L);
    }

    public static int count(PlayerMock player, Material material) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack != null && stack.getType() == material) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    public static List<String> messages(PlayerMock player) {
        List<String> messages = new ArrayList<>();
        String next;
        while ((next = player.nextMessage()) != null) {
            messages.add(next);
        }
        return messages;
    }

    /** Size of the open menu, or 0 when the player has none open. */
    public static int menuSize(PlayerMock player) {
        var top = player.getOpenInventory().getTopInventory();
        return top == null ? 0 : top.getSize();
    }

    /** Clicks a slot of whatever menu the player has open. */
    public InventoryClickEvent click(PlayerMock player, int slot, ClickType type) {
        InventoryView view = player.getOpenInventory();
        InventoryClickEvent event = new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, slot, type,
                InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(event);
        tick();
        return event;
    }

    @Override
    public void close() {
        try {
            MockBukkit.unmock();
        } catch (RuntimeException ignored) {
            // the global test listener may already have unmocked
        }
    }
}
