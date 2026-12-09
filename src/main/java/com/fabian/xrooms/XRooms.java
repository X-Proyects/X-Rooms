package com.fabian.xrooms;

import com.fabian.xapi.listeners.CommandFilterListener;
import com.fabian.xapi.metrics.Metrics;
import com.fabian.xapi.update.UpdateChecker;
import com.fabian.xapi.utils.DebugLogger;
import com.fabian.xrooms.bootstrap.XAPIBootstrapper;
import com.fabian.xrooms.commands.CommandManager;
import com.fabian.xrooms.listeners.RoomListener;
import com.fabian.xrooms.managers.ChatInputManager;
import com.fabian.xrooms.managers.ConfigManager;
import com.fabian.xrooms.managers.HologramManager;
import com.fabian.xrooms.managers.InventoryManager;
import com.fabian.xrooms.managers.PermissionManager;
import com.fabian.xrooms.managers.RoomManager;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

@Getter
public class XRooms extends JavaPlugin {

    private static XRooms instance;

    public static XRooms getInstance() {
        return instance;
    }

    DebugLogger.Context debugLogger;
    ConfigManager configManager;
    RoomManager roomManager;
    CommandManager commandManager;
    PermissionManager permissionManager;
    HologramManager hologramManager;
    ChatInputManager chatInputManager;
    InventoryManager inventoryManager;
    RoomListener roomListener;
    CommandFilterListener commandFilterListener;
    UpdateChecker updateChecker;
    Metrics metrics;

    Object hologramTask;
    Object schematicTask;
    private boolean xapiReady = false;

    /**
     * Convenience null-safe debug logging scoped to this X-Rooms plugin instance.
     */
    public static void debug(String category, String message) {
        if (instance != null && instance.debugLogger != null) {
            instance.debugLogger.debug(category, message);
        }
    }

    public static void debug(String category, String message, Throwable throwable) {
        if (instance != null && instance.debugLogger != null) {
            instance.debugLogger.debug(category, message, throwable);
        }
    }

    @Override
    public void onLoad() {
        this.xapiReady = XAPIBootstrapper.ensurePresent(this);
    }

    @Override
    public void onEnable() {
        instance = this;

        if (!xapiReady) {
            this.xapiReady = XAPIBootstrapper.ensurePresentOnEnable(this);
        }
        if (!xapiReady) {
            getLogger().severe("X-API is not loaded yet. Disabling X-Rooms until the server restarts.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        XRoomsRuntime.onEnable(this);
    }

    public void startSchematicTask() {
        if (!xapiReady) {
            return;
        }
        XRoomsRuntime.startSchematicTask(this);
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
        if (!xapiReady) {
            return;
        }
        XRoomsRuntime.onDisable(this);
    }
}
