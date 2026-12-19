package com.skyblockexp.ezauction.market;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

/** Small helper for the market data files: atomic writes so a crash never leaves a half-written file. */
public final class YamlDataFile {

    private final File file;
    private final Logger logger;

    public YamlDataFile(File dataFolder, String name, Logger logger) {
        this.file = new File(dataFolder, name);
        this.logger = logger;
    }

    public YamlConfiguration load() {
        return file.isFile() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
    }

    public synchronized void save(YamlConfiguration yaml) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            File tmp = new File(file.getPath() + ".tmp");
            yaml.save(tmp);
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException | RuntimeException ex) {
            logger.warning("[Market] Failed to save " + file.getName() + ": " + ex.getMessage());
        }
    }
}
