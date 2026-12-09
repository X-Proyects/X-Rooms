package com.fabian.xrooms;

import com.fabian.xapi.XAPI;
import com.fabian.xapi.colors.TextUtil;
import com.fabian.xapi.listeners.CommandFilterListener;
import com.fabian.xapi.metrics.Metrics;
import com.fabian.xapi.scheduler.SchedulerUtil;
import com.fabian.xapi.scheduler.ServerSupport;
import com.fabian.xapi.update.UpdateChecker;
import com.fabian.xapi.utils.DebugLogger;
import com.fabian.xrooms.commands.CommandManager;
import com.fabian.xrooms.hooks.XRoomsExpansion;
import com.fabian.xrooms.listeners.RoomListener;
import com.fabian.xrooms.managers.ChatInputManager;
import com.fabian.xrooms.managers.ConfigManager;
import com.fabian.xrooms.managers.HologramManager;
import com.fabian.xrooms.managers.InventoryManager;
import com.fabian.xrooms.managers.PermissionManager;
import com.fabian.xrooms.managers.RoomManager;
import com.fabian.xrooms.models.Room;
import com.fabian.xrooms.models.RoomState;
import com.fabian.xrooms.utils.WorldEditUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.Arrays;

/**
 * Isolated runtime lifecycle for {@link XRooms}.
 * Kept separate from {@link XRooms} so JVM bytecode verification does not load
 * {@code com.fabian.xapi.*} classes before {@code XAPIBootstrapper} runs in {@code onLoad()}.
 */
final class XRoomsRuntime {

    private XRoomsRuntime() {
    }

    static void onEnable(XRooms plugin) {
        // Ensure X-API and shared Adventure libraries are initialized
        XAPI.init(plugin);
        XAPI.loadAdventureLibraries();

        // Isolated per-plugin debug logger via X-API
        plugin.debugLogger = XAPI.createDebugLogger(plugin, "X-Rooms");
        plugin.debugLogger.debug("Dependency", "Initialized X-API v" + XAPI.getVersion());

        try {
            // Initialize config and language managers via X-API
            plugin.configManager = new ConfigManager(plugin);
            plugin.debugLogger.setDebug(plugin.configManager.getConfig().getBoolean("debug", false));
            plugin.debugLogger.debug("Config", "ConfigManager initialized");
        } catch (Exception e) {
            plugin.debugLogger.debug("Config", "Failed to initialize config managers", e);
            e.printStackTrace();
            Bukkit.getPluginManager().disablePlugin(plugin);
            return;
        }

        // Initialize remaining managers
        try {
            plugin.chatInputManager = new ChatInputManager(plugin);
            plugin.debugLogger.debug("Init", "ChatInputManager initialized (via X-API)");

            plugin.permissionManager = new PermissionManager(plugin);
            plugin.debugLogger.debug("Init", "PermissionManager initialized");
            plugin.roomManager = new RoomManager(plugin);
            plugin.debugLogger.debug("Init", "RoomManager initialized");
            plugin.commandManager = new CommandManager(plugin);
            plugin.debugLogger.debug("Init", "CommandManager initialized");
            plugin.hologramManager = new HologramManager(plugin);
            plugin.debugLogger.debug("Init", "HologramManager initialized (provider: " + plugin.hologramManager.getProviderName() + ")");
            plugin.inventoryManager = new InventoryManager(plugin);
            plugin.debugLogger.debug("Init", "InventoryManager initialized");

            // Register shared X-API MenuListener + RoomListener
            XAPI.registerMenuListener(plugin);
            plugin.roomListener = new RoomListener(plugin);
            plugin.getServer().getPluginManager().registerEvents(plugin.roomListener, plugin);
            plugin.debugLogger.debug("Init", "Listeners registered (X-API MenuListener, RoomListener)");

            // Hide namespaced commands (1.13+) and block colon syntax via X-API CommandFilterListener
            plugin.commandFilterListener = new CommandFilterListener(
                    plugin,
                    Arrays.asList("x-rooms", "xrooms"),
                    false,
                    "xrooms.admin.*",
                    () -> plugin.configManager.getMessage("no-permission")
            );
            plugin.debugLogger.debug("Init", "X-API CommandFilterListener registered");

            // PlaceholderAPI Integration
            if (plugin.getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
                plugin.debugLogger.debug("PAPI", "PlaceholderAPI found, registering expansion");
                new XRoomsExpansion(plugin).register();
            } else {
                plugin.debugLogger.debug("PAPI", "PlaceholderAPI not found, skipping expansion");
            }

            // Hologram Task (static unified scheduler)
            plugin.hologramTask = SchedulerUtil.runTaskTimer(plugin, () -> plugin.hologramManager.updateHolograms(), 20L, 100L);
            plugin.debugLogger.debug("Init", "Hologram update task scheduled");

            // Schematic Task
            startSchematicTask(plugin);
            plugin.debugLogger.debug("Init", "Schematic task started");

        } catch (Exception e) {
            plugin.debugLogger.debug("Init", "Failed to initialize managers", e);
            e.printStackTrace();
            Bukkit.getPluginManager().disablePlugin(plugin);
            return;
        }

        // Check for updates via X-API
        if (plugin.configManager.getConfig().getBoolean("updates.check", true)) {
            plugin.debugLogger.debug("Update", "Update checker enabled, scheduling check");
            final ConfigManager cm = plugin.configManager;
            plugin.updateChecker = XAPI.createUpdateChecker(plugin, 134537, key -> {
                String raw = cm.getRawTemplate(key);
                if (raw == null || raw.isEmpty()) return null;
                return cm.getPrefix() + raw
                        .replace("{current}", "%current%")
                        .replace("{latest}", "%latest%")
                        .replace("{link}", "%url%");
            });
            SchedulerUtil.runAsync(plugin, () -> plugin.updateChecker.checkForUpdates());
        }

        // Register update notification listener
        final UpdateChecker ucRef = plugin.updateChecker;
        plugin.getServer().getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onPlayerJoin(PlayerJoinEvent event) {
                Player player = event.getPlayer();
                if (!plugin.permissionManager.hasAdmin(player)) return;
                if (!plugin.configManager.getConfig().getBoolean("updates.notify-on-join", true)) return;
                if (ucRef == null) return;
                if (ucRef.isUpdateAvailable()) {
                    plugin.debugLogger.debug("UpdateListener", "Notifying admin " + player.getName() + " about update");
                    String current = plugin.getDescription().getVersion();
                    String latest = ucRef.getLatestVersion();
                    player.sendMessage(plugin.configManager.getMessage("update-available")
                            .replace("{latest}", latest != null ? latest : "?")
                            .replace("{current}", current));
                    player.sendMessage(plugin.configManager.getMessage("update-download")
                            .replace("{link}", ucRef.getDownloadUrl()));
                }
            }
        }, plugin);

        // Initialize bStats Metrics
        setupMetrics(plugin);

        Bukkit.getConsoleSender().sendMessage(TextUtil.translateColors(
                "&8[&bX-Rooms&8] &7----------------------------------------------"));
        Bukkit.getConsoleSender().sendMessage(TextUtil.translateColors(
                "&8[&bX-Rooms&8]   &aEnabled v" + plugin.getDescription().getVersion() + "! Enjoy rooms!"));
        Bukkit.getConsoleSender().sendMessage(TextUtil.translateColors(
                "&8[&bX-Rooms&8]   &fHolograms: &e" + plugin.hologramManager.getProviderName()
                + " &7| &fLanguage: &e" + plugin.configManager.getConfig().getString("language", "en").toUpperCase()
                + " &7| &fPlatform: &e" + ServerSupport.getServerType()));
        Bukkit.getConsoleSender().sendMessage(TextUtil.translateColors(
                "&8[&bX-Rooms&8] &7----------------------------------------------"));
    }

    static void startSchematicTask(XRooms plugin) {
        if (plugin.schematicTask != null) {
            SchedulerUtil.cancelTask(plugin.schematicTask);
            plugin.schematicTask = null;
        }

        int interval = plugin.configManager.getAutoResetInterval();
        if (interval > 0) {
            long ticks = interval * 60 * 20L;
            if (plugin.debugLogger != null) {
                plugin.debugLogger.debug("SchematicTask", "Scheduled auto-reset task: interval=" + interval + "min, ticks=" + ticks);
            }
            plugin.schematicTask = SchedulerUtil.runTaskTimer(plugin, () -> {
                for (Room room : plugin.roomManager.getAllRooms()) {
                    if (room.isSchematicEnabled() && room.getState() == RoomState.WAITING) {
                        WorldEditUtils.pasteSchematic(plugin, room);
                    }
                }
            }, ticks, ticks);
        }
    }

    private static void setupMetrics(XRooms plugin) {
        if (plugin.configManager.getConfig().getBoolean("metrics", true)) {
            try {
                plugin.metrics = XAPI.createMetrics(plugin, 30894);
                plugin.metrics.addCustomChart(new Metrics.SimplePie("total_rooms", () ->
                        String.valueOf(plugin.roomManager.getAllRooms().size())));
                plugin.metrics.addCustomChart(new Metrics.SimplePie("language", () ->
                        plugin.configManager.getConfig().getString("language", "en")));
            } catch (Exception e) {
                plugin.logWarning("Could not start bStats Metrics: " + e.getMessage());
            }
        }
    }

    static void onDisable(XRooms plugin) {
        if (plugin.debugLogger != null) {
            plugin.debugLogger.debug("Init", "Plugin disabling...");
        }
        if (plugin.hologramTask != null) {
            SchedulerUtil.cancelTask(plugin.hologramTask);
            plugin.hologramTask = null;
        }
        if (plugin.schematicTask != null) {
            SchedulerUtil.cancelTask(plugin.schematicTask);
            plugin.schematicTask = null;
        }
        if (plugin.roomListener != null) {
            plugin.roomListener.shutdown();
        }
        if (plugin.roomManager != null) {
            plugin.roomManager.saveAll();
        }
        if (plugin.hologramManager != null) {
            plugin.hologramManager.cleanup();
        }
        if (plugin.commandFilterListener != null) {
            plugin.commandFilterListener.unregister();
            plugin.commandFilterListener = null;
        }
        if (plugin.chatInputManager != null) {
            plugin.chatInputManager.unregister();
        }
        if (plugin.metrics != null) {
            plugin.metrics.shutdown();
            plugin.metrics = null;
        }
        DebugLogger.unregister(plugin);

        Bukkit.getConsoleSender().sendMessage(TextUtil.translateColors(
                "&8[&bX-Rooms&8] &7----------------------------------------------"));
        Bukkit.getConsoleSender().sendMessage(TextUtil.translateColors(
                "&8[&bX-Rooms&8]   &cDisabled v" + plugin.getDescription().getVersion() + "! Out."));
        Bukkit.getConsoleSender().sendMessage(TextUtil.translateColors(
                "&8[&bX-Rooms&8] &7----------------------------------------------"));
    }
}
