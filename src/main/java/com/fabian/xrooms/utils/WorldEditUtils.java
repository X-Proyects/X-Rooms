package com.fabian.xrooms.utils;

import com.fabian.xapi.scheduler.SchedulerUtil;
import com.fabian.xapi.utils.DebugLogger;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.function.Consumer;

public class WorldEditUtils {

    public static class RegionSelection {
        public Location min;
        public Location max;
        public String world;

        public RegionSelection(Location min, Location max, String world) {
            this.min = min;
            this.max = max;
            this.world = world;
        }
    }

    private static boolean isFaweEnabled() {
        return Bukkit.getPluginManager().isPluginEnabled("FastAsyncWorldEdit");
    }

    public static RegionSelection getSelection(Player player) {
        Plugin wePlugin = Bukkit.getPluginManager().getPlugin("WorldEdit");
        if (wePlugin == null) {
            wePlugin = Bukkit.getPluginManager().getPlugin("FastAsyncWorldEdit");
        }
        if (wePlugin == null) return null;

        boolean isModern = false;
        try {
            Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            isModern = true;
        } catch (ClassNotFoundException ignored) {}

        try {
            if (isModern) {
                return getModernSelection(player);
            } else {
                return getLegacySelection(player, wePlugin);
            }
        } catch (Exception e) {
            Throwable cause = e;
            if (e instanceof java.lang.reflect.InvocationTargetException) {
                cause = e.getCause();
            }

            if (cause != null && cause.getClass().getSimpleName().equals("IncompleteRegionException")) {
                return null;
            }

            e.printStackTrace();
            return null;
        }
    }

    private static RegionSelection getModernSelection(Player player) throws Exception {
        Class<?> bukkitAdapterClass = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");

        Method adaptPlayerMethod = bukkitAdapterClass.getMethod("adapt", Player.class);
        Object localPlayer = adaptPlayerMethod.invoke(null, player);

        Class<?> worldEditClass = Class.forName("com.sk89q.worldedit.WorldEdit");
        Object worldEditInstance = worldEditClass.getMethod("getInstance").invoke(null);
        Object sessionManager = worldEditInstance.getClass().getMethod("getSessionManager").invoke(worldEditInstance);

        Method getSessionMethod = null;
        for (Method m : sessionManager.getClass().getMethods()) {
            if (m.getName().equals("get") && m.getParameterCount() == 1) {
                if (m.getParameterTypes()[0].isAssignableFrom(localPlayer.getClass())) {
                    getSessionMethod = m;
                    break;
                }
            }
        }
        if (getSessionMethod == null) throw new NoSuchMethodException("Could not find SessionManager.get()");
        Object session = getSessionMethod.invoke(sessionManager, localPlayer);

        Method adaptWorldMethod = bukkitAdapterClass.getMethod("adapt", org.bukkit.World.class);
        Object world = adaptWorldMethod.invoke(null, player.getWorld());

        Method getSelectionMethod = session.getClass().getMethod("getSelection", Class.forName("com.sk89q.worldedit.world.World"));
        Object region = getSelectionMethod.invoke(session, world);

        if (region == null) return null;

        Object min = region.getClass().getMethod("getMinimumPoint").invoke(region);
        Object max = region.getClass().getMethod("getMaximumPoint").invoke(region);

        double minX = ((Number) min.getClass().getMethod("getX").invoke(min)).doubleValue();
        double minY = ((Number) min.getClass().getMethod("getY").invoke(min)).doubleValue();
        double minZ = ((Number) min.getClass().getMethod("getZ").invoke(min)).doubleValue();

        double maxX = ((Number) max.getClass().getMethod("getX").invoke(max)).doubleValue();
        double maxY = ((Number) max.getClass().getMethod("getY").invoke(max)).doubleValue();
        double maxZ = ((Number) max.getClass().getMethod("getZ").invoke(max)).doubleValue();

        return new RegionSelection(
            new Location(player.getWorld(), minX, minY, minZ),
            new Location(player.getWorld(), maxX, maxY, maxZ),
            player.getWorld().getName()
        );
    }

    private static RegionSelection getLegacySelection(Player player, Plugin wePlugin) throws Exception {
        Method getSelectionMethod = wePlugin.getClass().getMethod("getSelection", Player.class);
        Object selection = getSelectionMethod.invoke(wePlugin, player);

        if (selection == null) return null;

        Location min = (Location) selection.getClass().getMethod("getMinimumPoint").invoke(selection);
        Location max = (Location) selection.getClass().getMethod("getMaximumPoint").invoke(selection);

        return new RegionSelection(min, max, player.getWorld().getName());
    }

    public static void saveSchematic(Plugin plugin, com.fabian.xrooms.models.Room room, Player player) {
        saveSchematic(plugin, room, player, null);
    }

    private static void invokeCallback(Plugin plugin, Location loc, Consumer<Boolean> callback, boolean result) {
        if (callback != null) {
            if (loc == null && SchedulerUtil.isFolia()) {
                callback.accept(result);
            } else {
                SchedulerUtil.runRegion(plugin, loc, () -> callback.accept(result));
            }
        }
    }

    public static void saveSchematic(Plugin plugin, com.fabian.xrooms.models.Room room, Player player, Consumer<Boolean> callback) {
        Location callbackLoc = player.getLocation();
        File schematicsFolder = new File(plugin.getDataFolder(), "schematics");
        if (!schematicsFolder.exists()) schematicsFolder.mkdirs();
        File file = new File(schematicsFolder, room.getName() + ".schem");

        try {
            Class<?> bukkitAdapterClass = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
            Class<?> worldEditClass = Class.forName("com.sk89q.worldedit.WorldEdit");

            Object localPlayer = bukkitAdapterClass.getMethod("adapt", Player.class).invoke(null, player);
            Object worldEdit = worldEditClass.getMethod("getInstance").invoke(null);
            Object sessionManager = worldEdit.getClass().getMethod("getSessionManager").invoke(worldEdit);

            Method getSessionMethod = null;
            for (Method m : sessionManager.getClass().getMethods()) {
                if (m.getName().equals("get") && m.getParameterCount() == 1 && m.getParameterTypes()[0].isAssignableFrom(localPlayer.getClass())) {
                    getSessionMethod = m;
                    break;
                }
            }
            if (getSessionMethod == null) {
                invokeCallback(plugin, callbackLoc, callback, false);
                return;
            }
            Object session = getSessionMethod.invoke(sessionManager, localPlayer);
            Object world = bukkitAdapterClass.getMethod("adapt", org.bukkit.World.class).invoke(null, player.getWorld());
            Object region;
            try {
                region = session.getClass().getMethod("getSelection", Class.forName("com.sk89q.worldedit.world.World")).invoke(session, world);
            } catch (java.lang.reflect.InvocationTargetException e) {
                if (e.getCause() != null && e.getCause().getClass().getSimpleName().equals("IncompleteRegionException")) {
                    invokeCallback(plugin, callbackLoc, callback, false);
                    return;
                }
                throw e;
            }

            if (region == null) {
                invokeCallback(plugin, callbackLoc, callback, false);
                return;
            }

            Class<?> blockArrayClipboardClass = Class.forName("com.sk89q.worldedit.extent.clipboard.BlockArrayClipboard");
            Object clipboard = blockArrayClipboardClass.getConstructor(Class.forName("com.sk89q.worldedit.regions.Region")).newInstance(region);
            clipboard.getClass().getMethod("setOrigin", Class.forName("com.sk89q.worldedit.math.BlockVector3"))
                    .invoke(clipboard, region.getClass().getMethod("getMinimumPoint").invoke(region));

            Class<?> forwardExtentCopyClass = Class.forName("com.sk89q.worldedit.function.operation.ForwardExtentCopy");
            Object copyOperation = forwardExtentCopyClass.getConstructor(
                Class.forName("com.sk89q.worldedit.extent.Extent"),
                Class.forName("com.sk89q.worldedit.regions.Region"),
                Class.forName("com.sk89q.worldedit.extent.Extent"),
                Class.forName("com.sk89q.worldedit.math.BlockVector3")
            ).newInstance(world, region, clipboard, region.getClass().getMethod("getMinimumPoint").invoke(region));

            Runnable writeFileTask = () -> SchedulerUtil.runAsync(plugin, () -> {
                try {
                    Class<?> builtInClipboardFormatClass = Class.forName("com.sk89q.worldedit.extent.clipboard.io.BuiltInClipboardFormat");
                    Object format = builtInClipboardFormatClass.getField("SPONGE_SCHEMATIC").get(null);

                    try (OutputStream os = new FileOutputStream(file)) {
                        Object writer = format.getClass().getMethod("getWriter", OutputStream.class).invoke(format, os);
                        writer.getClass().getMethod("write", Class.forName("com.sk89q.worldedit.extent.clipboard.Clipboard")).invoke(writer, clipboard);
                        writer.getClass().getMethod("close").invoke(writer);
                    }
                    invokeCallback(plugin, callbackLoc, callback, true);
                } catch (Exception e) {
                    e.printStackTrace();
                    invokeCallback(plugin, callbackLoc, callback, false);
                }
            });

            if (isFaweEnabled()) {
                SchedulerUtil.runAsync(plugin, () -> {
                    try {
                        Class<?> operationsClass = Class.forName("com.sk89q.worldedit.function.operation.Operations");
                        operationsClass.getMethod("complete", Class.forName("com.sk89q.worldedit.function.operation.Operation")).invoke(null, copyOperation);
                        writeFileTask.run();
                    } catch (Exception e) {
                        e.printStackTrace();
                        invokeCallback(plugin, callbackLoc, callback, false);
                    }
                });
            } else {
                // Standard WorldEdit requires world reads on the region/main thread
                SchedulerUtil.runRegion(plugin, callbackLoc, () -> {
                    try {
                        Class<?> operationsClass = Class.forName("com.sk89q.worldedit.function.operation.Operations");
                        operationsClass.getMethod("complete", Class.forName("com.sk89q.worldedit.function.operation.Operation")).invoke(null, copyOperation);
                        writeFileTask.run();
                    } catch (Exception e) {
                        e.printStackTrace();
                        invokeCallback(plugin, callbackLoc, callback, false);
                    }
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
            invokeCallback(plugin, callbackLoc, callback, false);
        }
    }

    public static void pasteSchematic(Plugin plugin, com.fabian.xrooms.models.Room room) {
        pasteSchematic(plugin, room, null);
    }

    public static void pasteSchematic(Plugin plugin, com.fabian.xrooms.models.Room room, Consumer<Boolean> callback) {
        File schematicsFolder = new File(plugin.getDataFolder(), "schematics");
        File file = new File(schematicsFolder, room.getName() + ".schem");
        DebugLogger.forPlugin(plugin).debug("WorldEditUtils", "Pasting schematic for room " + room.getName() + " (file=" + file.getName() + ")");
        if (!file.exists()) {
            invokeCallback(plugin, null, callback, false);
            return;
        }

        org.bukkit.World bukkitWorld = Bukkit.getWorld(room.getWorldName());
        if (bukkitWorld == null) {
            invokeCallback(plugin, null, callback, false);
            return;
        }
        Location anchorLoc = new Location(bukkitWorld, room.getMinX(), room.getMinY(), room.getMinZ());

        SchedulerUtil.runAsync(plugin, () -> {
            try {
                Class<?> bukkitAdapterClass = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter");
                Class<?> clipboardFormatsClass = Class.forName("com.sk89q.worldedit.extent.clipboard.io.ClipboardFormats");
                Object format = clipboardFormatsClass.getMethod("findByFile", File.class).invoke(null, file);
                if (format == null) {
                    invokeCallback(plugin, anchorLoc, callback, false);
                    return;
                }

                Object clipboard;
                try (InputStream is = new FileInputStream(file)) {
                    Object reader = format.getClass().getMethod("getReader", InputStream.class).invoke(format, is);
                    clipboard = reader.getClass().getMethod("read").invoke(reader);
                    reader.getClass().getMethod("close").invoke(reader);
                }

                if (clipboard == null) {
                    invokeCallback(plugin, anchorLoc, callback, false);
                    return;
                }

                Object world = bukkitAdapterClass.getMethod("adapt", org.bukkit.World.class).invoke(null, bukkitWorld);
                Class<?> worldEditClass = Class.forName("com.sk89q.worldedit.WorldEdit");
                Object worldEdit = worldEditClass.getMethod("getInstance").invoke(null);

                Class<?> clipboardHolderClass = Class.forName("com.sk89q.worldedit.session.ClipboardHolder");
                Object holder = clipboardHolderClass.getConstructor(Class.forName("com.sk89q.worldedit.extent.clipboard.Clipboard")).newInstance(clipboard);

                Class<?> blockVector3Class = Class.forName("com.sk89q.worldedit.math.BlockVector3");
                Object pastePos = blockVector3Class.getMethod("at", double.class, double.class, double.class)
                        .invoke(null, room.getMinX(), room.getMinY(), room.getMinZ());

                Runnable pasteAction = () -> {
                    try {
                        DebugLogger.forPlugin(plugin).debug("WorldEditUtils", "Starting paste for room " + room.getName());
                        Object editSession = worldEdit.getClass().getMethod("newEditSession", Class.forName("com.sk89q.worldedit.world.World")).invoke(worldEdit, world);
                        Object pasteOperation = holder.getClass().getMethod("createPaste", Class.forName("com.sk89q.worldedit.extent.Extent")).invoke(holder, editSession);
                        pasteOperation.getClass().getMethod("to", blockVector3Class).invoke(pasteOperation, pastePos);
                        pasteOperation.getClass().getMethod("ignoreAirBlocks", boolean.class).invoke(pasteOperation, false);

                        Class<?> operationsClass = Class.forName("com.sk89q.worldedit.function.operation.Operations");
                        operationsClass.getMethod("complete", Class.forName("com.sk89q.worldedit.function.operation.Operation")).invoke(null, pasteOperation);
                        editSession.getClass().getMethod("close").invoke(editSession);

                        DebugLogger.forPlugin(plugin).debug("WorldEditUtils", "Paste completed for room " + room.getName());
                        invokeCallback(plugin, anchorLoc, callback, true);
                    } catch (Exception e) {
                        e.printStackTrace();
                        invokeCallback(plugin, anchorLoc, callback, false);
                    }
                };

                if (isFaweEnabled()) {
                    pasteAction.run();
                } else {
                    SchedulerUtil.runRegion(plugin, anchorLoc, pasteAction);
                }
            } catch (Exception e) {
                e.printStackTrace();
                invokeCallback(plugin, anchorLoc, callback, false);
            }
        });
    }
}