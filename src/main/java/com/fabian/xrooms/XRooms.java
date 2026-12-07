package com.fabian.xrooms;

import com.fabian.xapi.XAPI;
import com.fabian.xapi.metrics.Metrics;
import com.fabian.xapi.scheduler.SchedulerUtil;
import com.fabian.xapi.scheduler.ServerSupport;
import com.fabian.xapi.update.UpdateChecker;
import com.fabian.xrooms.managers.ConfigManager;
import com.fabian.xrooms.commands.CommandManager;
import com.fabian.xrooms.managers.PermissionManager;
import com.fabian.xrooms.managers.RoomManager;
import com.fabian.xrooms.managers.HologramManager;
import com.fabian.xrooms.managers.ChatInputManager;
import com.fabian.xrooms.managers.InventoryManager;
import com.fabian.xrooms.utils.DebugLogger;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.plugin.java.JavaPlugin;

@Getter
public class XRooms extends JavaPlugin {

    private static XRooms instance;

    public static XRooms getInstance() {
        return instance;
    }

    private ConfigManager configManager;
    private RoomManager roomManager;
    private CommandManager commandManager;
    private PermissionManager permissionManager;
    private HologramManager hologramManager;
    private ChatInputManager chatInputManager;
    private InventoryManager inventoryManager;
    private com.fabian.xrooms.listeners.RoomListener roomListener;
    private UpdateChecker updateChecker;
    private Metrics metrics;

    private Object hologramTask;
    private Object schematicTask;

    @Override
    public void onEnable() {
        instance = this;

        // Initialize the unified debug system (canonical DebugLogger) before anything logs
        DebugLogger.init(this, "X-Rooms");

        // Ensure X-API and shared Adventure libraries are initialized
        DebugLogger.debug("Dependency", "Initializing X-API...");
        XAPI.init(this);
        XAPI.loadAdventureLibraries();

        try {
            // Initialize config managers first
            this.configManager = new ConfigManager(this);
            DebugLogger.setDebug(this.configManager.getConfig().getBoolean("debug", false));
            DebugLogger.debug("Config", "ConfigManager initialized");
        } catch (Exception e) {
            DebugLogger.debug("Config", "Failed to initialize config managers", e);
            e.printStackTrace();
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        // Initialize remaining managers
        try {
            this.chatInputManager = new ChatInputManager(this);
            DebugLogger.debug("Init", "ChatInputManager initialized");

            this.permissionManager = new PermissionManager(this);
            DebugLogger.debug("Init", "PermissionManager initialized");
            this.roomManager = new RoomManager(this);
            DebugLogger.debug("Init", "RoomManager initialized");
            this.commandManager = new CommandManager(this);
            DebugLogger.debug("Init", "CommandManager initialized");
            this.hologramManager = new HologramManager(this);
            DebugLogger.debug("Init", "HologramManager initialized (provider: " + hologramManager.getProviderName() + ")");
            this.inventoryManager = new InventoryManager(this);
            DebugLogger.debug("Init", "InventoryManager initialized");

            // Register Listeners
            this.roomListener = new com.fabian.xrooms.listeners.RoomListener(this);
            getServer().getPluginManager().registerEvents(new com.fabian.xrooms.listeners.MenuListener(), this);
            getServer().getPluginManager().registerEvents(this.roomListener, this);
            DebugLogger.debug("Init", "Listeners registered (MenuListener, RoomListener)");

            // Hide namespaced commands (1.13+)
            try {
                Class.forName("org.bukkit.event.player.PlayerCommandSendEvent");
                getServer().getPluginManager().registerEvents(new com.fabian.xrooms.listeners.CommandFilterListener(), this);
                DebugLogger.debug("Init", "CommandFilterListener registered");
            } catch (ClassNotFoundException ignored) {}

            // PlaceholderAPI Integration
            if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
                DebugLogger.debug("PAPI", "PlaceholderAPI found, registering expansion");
                new com.fabian.xrooms.hooks.XRoomsExpansion(this).register();
            } else {
                DebugLogger.debug("PAPI", "PlaceholderAPI not found, skipping expansion");
            }

            // Hologram Task (static unified scheduler)
            this.hologramTask = SchedulerUtil.runTaskTimer(this, () -> hologramManager.updateHolograms(), 20L, 100L);
            DebugLogger.debug("Init", "Hologram update task scheduled");

            // Schematic Task
            startSchematicTask();
            DebugLogger.debug("Init", "Schematic task started");

        } catch (Exception e) {
            DebugLogger.debug("Init", "Failed to initialize managers", e);
            e.printStackTrace();
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        // Check for updates via X-API
        if (configManager.getConfig().getBoolean("updates.check", true)) {
            DebugLogger.debug("Update", "Update checker enabled, scheduling check");
            final ConfigManager cm = configManager;
            this.updateChecker = XAPI.createUpdateChecker(this, 134537, key -> {
                String raw = cm.getMessages().getString(key);
                if (raw == null || raw.isEmpty()) return null;
                return cm.getPrefix() + raw
                        .replace("{current}", "%current%")
                        .replace("{latest}", "%latest%")
                        .replace("{link}", "%url%");
            });
            SchedulerUtil.runAsync(this, () -> updateChecker.checkForUpdates());
        }

        // Register update notification listener
        final UpdateChecker ucRef = this.updateChecker;
        getServer().getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @EventHandler
            public void onPlayerJoin(org.bukkit.event.player.PlayerJoinEvent event) {
                org.bukkit.entity.Player player = event.getPlayer();
                if (!permissionManager.hasAdmin(player)) return;
                if (!configManager.getConfig().getBoolean("updates.notify-on-join", true)) return;
                if (ucRef == null) return;
                if (ucRef.isUpdateAvailable()) {
                    DebugLogger.debug("UpdateListener", "Notifying admin " + player.getName() + " about update");
                    String current = getDescription().getVersion();
                    String latest = ucRef.getLatestVersion();
                    player.sendMessage(configManager.getMessage("update-available")
                            .replace("{latest}", latest != null ? latest : "?")
                            .replace("{current}", current));
                    player.sendMessage(configManager.getMessage("update-download")
                            .replace("{link}", ucRef.getDownloadUrl()));
                }
            }
        }, this);

        // Initialize bStats Metrics
        setupMetrics();

        Bukkit.getConsoleSender().sendMessage(ChatColor.translateAlternateColorCodes('&',
                "&8[&bX-Rooms&8] &7----------------------------------------------"));
        Bukkit.getConsoleSender().sendMessage(ChatColor.translateAlternateColorCodes('&',
                "&8[&bX-Rooms&8]   &aEnabled v" + getDescription().getVersion() + "! Enjoy rooms!"));
        Bukkit.getConsoleSender().sendMessage(ChatColor.translateAlternateColorCodes('&',
                "&8[&bX-Rooms&8]   &fHolograms: &e" + hologramManager.getProviderName()
                + " &7| &fLanguage: &e" + configManager.getConfig().getString("language", "en").toUpperCase()
                + " &7| &fPlatform: &e" + ServerSupport.getServerType()));
        Bukkit.getConsoleSender().sendMessage(ChatColor.translateAlternateColorCodes('&',
                "&8[&bX-Rooms&8] &7----------------------------------------------"));
    }

    public void startSchematicTask() {
        if (schematicTask != null) {
            SchedulerUtil.cancelTask(schematicTask);
            schematicTask = null;
        }

        int interval = configManager.getAutoResetInterval();
        if (interval > 0) {
            long ticks = interval * 60 * 20L;
            DebugLogger.debug("SchematicTask", "Scheduled auto-reset task: interval=" + interval + "min, ticks=" + ticks);
            this.schematicTask = SchedulerUtil.runTaskTimer(this, () -> {
                for (com.fabian.xrooms.models.Room room : roomManager.getAllRooms()) {
                    if (room.isSchematicEnabled() && room.getState() == com.fabian.xrooms.models.RoomState.WAITING) {
                        com.fabian.xrooms.utils.WorldEditUtils.pasteSchematic(this, room);
                    }
                }
            }, ticks, ticks);
        }
    }

    private void setupMetrics() {
        if (configManager.getConfig().getBoolean("metrics", true)) {
            try {
                this.metrics = XAPI.createMetrics(this, 30894);
                this.metrics.addCustomChart(new Metrics.SimplePie("total_rooms", () ->
                        String.valueOf(roomManager.getAllRooms().size())));
                this.metrics.addCustomChart(new Metrics.SimplePie("language", () ->
                        configManager.getConfig().getString("language", "en")));
            } catch (Exception e) {
                logWarning("Could not start bStats Metrics: " + e.getMessage());
            }
        }
    }

    public void logInfo(String message) {
        getLogger().info(message);
    }

    public void logWarning(String message) {
        getLogger().warning(message);
    }

    public void logError(String message) {
        getLogger().severe(message);
    }

    @Override
    public void onDisable() {
        DebugLogger.debug("Init", "Plugin disabling...");
        if (hologramTask != null) {
            SchedulerUtil.cancelTask(hologramTask);
            hologramTask = null;
        }
        if (schematicTask != null) {
            SchedulerUtil.cancelTask(schematicTask);
            schematicTask = null;
        }
        if (roomListener != null) {
            roomListener.shutdown();
        }
        if (roomManager != null) {
            roomManager.saveAll();
        }
        if (hologramManager != null) {
            hologramManager.cleanup();
        }
        if (metrics != null) {
            metrics.shutdown();
            metrics = null;
        }

        Bukkit.getConsoleSender().sendMessage(ChatColor.translateAlternateColorCodes('&',
                "&8[&bX-Rooms&8] &7----------------------------------------------"));
        Bukkit.getConsoleSender().sendMessage(ChatColor.translateAlternateColorCodes('&',
                "&8[&bX-Rooms&8]   &cDisabled v" + getDescription().getVersion() + "! Out."));
        Bukkit.getConsoleSender().sendMessage(ChatColor.translateAlternateColorCodes('&',
                "&8[&bX-Rooms&8] &7----------------------------------------------"));
    }
}
