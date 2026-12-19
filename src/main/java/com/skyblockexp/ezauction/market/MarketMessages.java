package com.skyblockexp.ezauction.market;

import java.io.File;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Looks up the {@code market:} messages of the active language. The jar's bundled language file is
 * used as the baseline so servers that upgraded without regenerating their message files still get
 * every string; the file in the plugin data folder overrides it.
 */
public final class MarketMessages {

    private final YamlConfiguration defaults;
    private final YamlConfiguration overrides;

    public MarketMessages(YamlConfiguration defaults, YamlConfiguration overrides) {
        this.defaults = defaults;
        this.overrides = overrides;
    }

    public static MarketMessages load(JavaPlugin plugin, String languageCode) {
        String lang = languageCode == null || languageCode.isBlank() ? "en" : languageCode;
        YamlConfiguration bundled = readBundled(plugin, lang);
        if (bundled == null) {
            bundled = readBundled(plugin, "en");
        }
        File file = new File(plugin.getDataFolder(), "messages/messages_" + lang + ".yml");
        YamlConfiguration local = file.isFile() ? YamlConfiguration.loadConfiguration(file) : null;
        return new MarketMessages(bundled != null ? bundled : new YamlConfiguration(), local);
    }

    private static YamlConfiguration readBundled(JavaPlugin plugin, String lang) {
        try (var in = plugin.getResource("messages/messages_" + lang + ".yml")) {
            if (in == null) {
                return null;
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                return YamlConfiguration.loadConfiguration(reader);
            }
        } catch (Exception ex) {
            return null;
        }
    }

    /** Raw template, e.g. {@code raw("watch.added")} reads {@code market.watch.added}. */
    public String raw(String key) {
        String path = "market." + key;
        String value = overrides != null ? overrides.getString(path) : null;
        if (value == null) {
            value = defaults.getString(path);
        }
        return value != null ? value : key;
    }

    /** Colourised message with {@code {placeholder}} replacements given as key/value pairs. */
    public String get(String key, String... replacements) {
        String text = raw(key);
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            text = text.replace("{" + replacements[i] + "}", replacements[i + 1] != null ? replacements[i + 1] : "");
        }
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
