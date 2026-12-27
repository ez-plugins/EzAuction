package com.skyblockexp.ezauction.harness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** {@code /auction reload} applies every configuration file to the running plugin. */
class ReloadFlowTest {

    private PluginHarness h;
    private PlayerMock seller;

    @BeforeEach
    void start() {
        h = new PluginHarness();
        seller = h.player("Seller");
    }

    @AfterEach
    void stop() {
        h.close();
    }

    private File config(String name) {
        return new File(h.plugin.getDataFolder(), name);
    }

    private void set(String file, String key, Object value) throws Exception {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(config(file));
        yaml.set(key, value);
        yaml.save(config(file));
    }

    private void sellDiamonds() {
        h.hold(seller, Material.DIAMOND, 1);
        h.run(seller, "auction sell 100");
    }

    @Test
    void appliesSettingsThatWereOnlyReadAtStartup() throws Exception {
        set("auction.yml", "listings.max-listings-per-player", 1);
        h.run(seller, "auction reload");

        sellDiamonds();
        sellDiamonds();

        assertEquals(1, h.auctions().listActiveListings().size());
    }

    @Test
    void appliesTheOtherConfigurationFilesToo() throws Exception {
        set("messages/messages_en.yml", "backend.restrictions.blacklisted", "Nope, not that");
        set("auction.yml", "restrictions.blacklist.materials", java.util.List.of("DIAMOND"));
        h.run(seller, "auction reload");
        seller.setOp(false);
        seller.addAttachment(h.plugin, "ezauction.auction", true);
        seller.addAttachment(h.plugin, "ezauction.auction.sell", true);
        PluginHarness.messages(seller);

        sellDiamonds();

        assertTrue(PluginHarness.messages(seller).stream().anyMatch(m -> m.contains("Nope, not that")));
    }

    @Test
    void keepsStoredListingsAcrossRepeatedReloads() {
        sellDiamonds();
        var before = h.auctions();

        h.run(seller, "auction reload");
        h.run(seller, "auction reload");

        assertNotSame(before, h.auctions());
        assertEquals(1, h.auctions().listActiveListings().size());
        assertTrue(h.plugin.isEnabled());
    }

    @Test
    void closesOpenMenus() {
        h.run(seller, "auction");
        assertEquals(54, PluginHarness.menuSize(seller));

        h.run(seller, "auction reload");

        assertTrue(PluginHarness.menuSize(seller) < 54);
    }

    @Test
    void changesNothingWhenAFileIsBroken() throws Exception {
        sellDiamonds();
        var before = h.auctions();
        Files.writeString(config("discord.yml").toPath(), "key: [unclosed");
        PluginHarness.messages(seller);

        h.run(seller, "auction reload");

        assertSame(before, h.auctions());
        assertTrue(PluginHarness.messages(seller).stream().anyMatch(m -> m.contains("discord.yml")));
    }
}
