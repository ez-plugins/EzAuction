package com.skyblockexp.ezauction.compat;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Folia-aware scheduler facade.
 *
 * <p>On Paper/Spigot every method is a thin pass-through to the Bukkit scheduler. On Folia (regionised
 * threading) there is no main thread, so work has to run where the data it touches is owned:</p>
 * <ul>
 *   <li>{@link #run}, {@link #runLater}, {@link #runTimer}: the global region. Use only for work that does
 *       not touch entities, inventories or blocks (maps, economy bookkeeping, plain files).</li>
 *   <li>{@link #runFor}, {@link #runForLater}, {@link #runForTimer}: the thread that owns an entity. Use for
 *       anything that opens inventories, gives items or teleports a player.</li>
 *   <li>{@link #runAt}: the region that owns a location.</li>
 *   <li>{@link #runAsync}: off-thread work (disk, HTTP).</li>
 * </ul>
 * All methods return a {@link Task} handle, because Folia's {@code ScheduledTask} is not a
 * {@link BukkitTask}. Folia types are only touched inside {@link FoliaImpl}, so Spigot servers never load them.
 */
public final class Scheduler {

    /** Cancellable handle to a scheduled task. */
    public interface Task {
        void cancel();

        boolean isCancelled();

        /** A handle that does nothing (the task never ran, e.g. because the entity was gone). */
        Task NONE = new Task() {
            @Override
            public void cancel() {}

            @Override
            public boolean isCancelled() {
                return true;
            }
        };
    }

    private static final boolean FOLIA = detectFolia();

    private Scheduler() {
    }

    /** @return {@code true} if the running server is Folia (regionised threading). */
    public static boolean isFolia() {
        return FOLIA;
    }

    /** The plugin that owns this class; used by the overloads that do not take a plugin. */
    private static Plugin owner() {
        return JavaPlugin.getProvidingPlugin(Scheduler.class);
    }

    private static Task wrap(BukkitTask task) {
        return new Task() {
            @Override
            public void cancel() {
                task.cancel();
            }

            @Override
            public boolean isCancelled() {
                return task.isCancelled();
            }
        };
    }

    // ------------------------------------------------------------------ global region / main thread

    /** Runs a task on the main thread (Paper) or the global region (Folia). Do not touch entities here on Folia. */
    public static Task run(Plugin plugin, Runnable task) {
        if (FOLIA) {
            return FoliaImpl.global(plugin, task);
        }
        return wrap(Bukkit.getScheduler().runTask(plugin, task));
    }

    public static Task runLater(Plugin plugin, Runnable task, long delayTicks) {
        if (FOLIA) {
            return FoliaImpl.globalLater(plugin, task, delayTicks);
        }
        return wrap(Bukkit.getScheduler().runTaskLater(plugin, task, delayTicks));
    }

    public static Task runTimer(Plugin plugin, Runnable task, long delayTicks, long periodTicks) {
        if (FOLIA) {
            return FoliaImpl.globalTimer(plugin, task, delayTicks, periodTicks);
        }
        return wrap(Bukkit.getScheduler().runTaskTimer(plugin, task, delayTicks, periodTicks));
    }

    /** Runs a task off the tick thread (disk, network). It must not touch Bukkit state. */
    public static Task runAsync(Plugin plugin, Runnable task) {
        if (FOLIA) {
            return FoliaImpl.async(plugin, task);
        }
        return wrap(Bukkit.getScheduler().runTaskAsynchronously(plugin, task));
    }

    // ------------------------------------------------------------------ entity-owned work

    /**
     * Runs a task on the thread that owns {@code entity}. {@code retired} runs instead if the entity is removed
     * (player left) before the task could run; it may be {@code null}.
     */
    public static Task runFor(Plugin plugin, Entity entity, Runnable task, Runnable retired) {
        if (entity == null) {
            return Task.NONE;
        }
        if (FOLIA) {
            return FoliaImpl.entity(plugin, entity, task, retired, 0L);
        }
        return wrap(Bukkit.getScheduler().runTask(plugin, task));
    }

    public static Task runFor(Plugin plugin, Entity entity, Runnable task) {
        return runFor(plugin, entity, task, null);
    }

    /** Same as {@link #runFor(Plugin, Entity, Runnable)} but resolves the plugin itself. */
    public static Task runFor(Entity entity, Runnable task) {
        return entity == null ? Task.NONE : runFor(owner(), entity, task, null);
    }

    public static Task runForLater(Plugin plugin, Entity entity, Runnable task, long delayTicks) {
        if (entity == null) {
            return Task.NONE;
        }
        if (FOLIA) {
            return FoliaImpl.entity(plugin, entity, task, null, Math.max(1L, delayTicks));
        }
        return wrap(Bukkit.getScheduler().runTaskLater(plugin, task, delayTicks));
    }

    /** Repeating task bound to an entity; it stops by itself when the entity is removed. */
    public static Task runForTimer(Plugin plugin, Entity entity, Runnable task, long delayTicks, long periodTicks) {
        if (entity == null) {
            return Task.NONE;
        }
        if (FOLIA) {
            return FoliaImpl.entityTimer(plugin, entity, task, delayTicks, periodTicks);
        }
        return wrap(Bukkit.getScheduler().runTaskTimer(plugin, task, delayTicks, periodTicks));
    }

    /** Runs on the region that owns {@code location}. */
    public static Task runAt(Plugin plugin, Location location, Runnable task) {
        if (FOLIA) {
            return FoliaImpl.region(plugin, location, task);
        }
        return wrap(Bukkit.getScheduler().runTask(plugin, task));
    }

    /**
     * Runs {@code task} right away when the current thread owns {@code entity} (always on Paper), otherwise
     * hands it to the entity's own thread. {@code retired} runs instead if the entity vanishes first, so a
     * caller can fall back to storing an item instead of losing it.
     */
    public static void runOwned(Entity entity, Runnable task, Runnable retired) {
        if (isOwnedByCurrentThread(entity)) {
            task.run();
        } else {
            runFor(owner(), entity, task, retired);
        }
    }

    /**
     * {@code true} when the current thread may touch {@code entity}: always on Paper, and on Folia only when
     * the entity belongs to the region this thread is ticking.
     */
    public static boolean isOwnedByCurrentThread(Entity entity) {
        return !FOLIA || entity == null || Bukkit.isOwnedByCurrentRegion(entity);
    }

    private static boolean detectFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /** All direct uses of the Folia scheduler API live here and are only reached when {@link #FOLIA} is true. */
    private static final class FoliaImpl {

        private static Task wrap(ScheduledTask task) {
            if (task == null) {
                return Task.NONE;
            }
            return new Task() {
                @Override
                public void cancel() {
                    task.cancel();
                }

                @Override
                public boolean isCancelled() {
                    return task.isCancelled();
                }
            };
        }

        static Task global(Plugin plugin, Runnable task) {
            return wrap(Bukkit.getGlobalRegionScheduler().run(plugin, t -> task.run()));
        }

        static Task globalLater(Plugin plugin, Runnable task, long delay) {
            return wrap(Bukkit.getGlobalRegionScheduler().runDelayed(plugin, t -> task.run(), Math.max(1L, delay)));
        }

        static Task globalTimer(Plugin plugin, Runnable task, long delay, long period) {
            return wrap(Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, t -> task.run(),
                    Math.max(1L, delay), Math.max(1L, period)));
        }

        static Task async(Plugin plugin, Runnable task) {
            return wrap(Bukkit.getAsyncScheduler().runNow(plugin, t -> task.run()));
        }

        static Task entity(Plugin plugin, Entity entity, Runnable task, Runnable retired, long delay) {
            if (delay > 0) {
                return wrap(entity.getScheduler().runDelayed(plugin, t -> task.run(), retired, delay));
            }
            return wrap(entity.getScheduler().run(plugin, t -> task.run(), retired));
        }

        static Task entityTimer(Plugin plugin, Entity entity, Runnable task, long delay, long period) {
            return wrap(entity.getScheduler().runAtFixedRate(plugin, t -> task.run(), null,
                    Math.max(1L, delay), Math.max(1L, period)));
        }

        static Task region(Plugin plugin, Location location, Runnable task) {
            return wrap(Bukkit.getRegionScheduler().run(plugin, location, t -> task.run()));
        }
    }
}
