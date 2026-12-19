package com.skyblockexp.ezauction.market;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

/**
 * Append-only, human readable log of auction activity for admins ({@code audit.log}). Writes happen on a
 * background thread so the server thread never waits on disk, values are sanitised so a player cannot
 * forge log lines, and the file is rotated once to {@code audit.log.1} when it grows too large.
 */
public final class AuditLog {

    private static final int MAX_FIELD = 120;

    private final boolean enabled;
    private final File file;
    private final long maxBytes;
    private final Logger logger;
    private final ExecutorService writer;

    AuditLog(MarketConfiguration.AuditLogSettings settings, File dataFolder, Logger logger) {
        this.enabled = settings.enabled();
        this.file = new File(dataFolder, "audit.log");
        this.maxBytes = Math.max(64L, settings.maxSizeKb()) * 1024L;
        this.logger = logger;
        this.writer = enabled ? Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "EzAuction-AuditLog");
            t.setDaemon(true);
            return t;
        }) : null;
    }

    public boolean enabled() {
        return enabled;
    }

    /** Logs {@code EVENT | key=value | ...}; {@code fields} alternates keys and values. */
    public void log(String event, String... fields) {
        if (!enabled) {
            return;
        }
        String line = format(Instant.now(), event, fields);
        try {
            writer.execute(() -> append(line));
        } catch (RuntimeException ignored) {
            // executor already shut down
        }
    }

    static String format(Instant time, String event, String... fields) {
        StringBuilder sb = new StringBuilder(time.toString()).append(" | ").append(clean(event));
        for (int i = 0; i + 1 < fields.length; i += 2) {
            sb.append(" | ").append(clean(fields[i])).append('=').append(clean(fields[i + 1]));
        }
        return sb.toString();
    }

    /** Strips control characters and the field separator, and caps the length. */
    static String clean(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(Math.min(value.length(), MAX_FIELD));
        for (int i = 0; i < value.length() && sb.length() < MAX_FIELD; i++) {
            char c = value.charAt(i);
            sb.append(Character.isISOControl(c) || c == '|' ? ' ' : c);
        }
        return sb.toString();
    }

    private void append(String line) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            if (file.isFile() && file.length() > maxBytes) {
                File old = new File(file.getPath() + ".1");
                Files.move(file.toPath(), old.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.writeString(file.toPath(), line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException | RuntimeException ex) {
            logger.warning("[Market] Could not write audit.log: " + ex.getMessage());
        }
    }

    /** Flushes pending lines (used on shutdown). */
    public void close() {
        if (writer == null) {
            return;
        }
        writer.shutdown();
        try {
            writer.awaitTermination(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
