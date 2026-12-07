package com.fabian.xrooms.managers;

import com.fabian.xrooms.XRooms;
import lombok.Getter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import com.fabian.xapi.colors.TextUtil;
import com.fabian.xapi.config.ConfigUpdater;
import com.fabian.xrooms.utils.DebugLogger;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

@Getter
public class ConfigManager {

    private final XRooms plugin;
    private FileConfiguration config;
    private FileConfiguration messages;

    private String prefix;

    private boolean useOwnInventory;
    private int startCountdown;
    private String barrierMaterial;
    private boolean restoreOnQuit;
    private int entryTitleCooldown;
    private int endDelay;
    private int autoResetInterval;

    private final Map<String, Integer> abilitiesLimits = new HashMap<>();

    public ConfigManager(XRooms plugin) {
        this.plugin = plugin;
        
        File configFile = new File(plugin.getDataFolder(), "config.yml");
        DebugLogger.debug("ConfigManager", "Loading config.yml");
        if (configFile.exists()) {
            FileConfiguration currentConfig = YamlConfiguration.loadConfiguration(configFile);
            int currentVersion = currentConfig.getInt("code", 0);
            
            // Get internal version from resource
            FileConfiguration internalConfig = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(plugin.getResource("config.yml"), StandardCharsets.UTF_8));
            int internalVersion = internalConfig.getInt("code", 0);
            
            if (currentVersion < internalVersion) {
                DebugLogger.debug("ConfigManager", "Config outdated: v" + currentVersion + " -> v" + internalVersion);
                plugin.logInfo("Updating config.yml from version " + currentVersion + " to " + internalVersion);
                
                File backupFile = new File(plugin.getDataFolder(), "config_old.yml");
                try {
                    com.google.common.io.Files.copy(configFile, backupFile);
                } catch (java.io.IOException e) {
                    plugin.logWarning("Could not create backup of config.yml");
                }
            }
        } else {
            plugin.saveDefaultConfig();
        }
        
        try {
            ConfigUpdater.update(plugin, "config.yml", configFile);
            DebugLogger.debug("ConfigManager", "ConfigUpdater merged config.yml");
        } catch (Exception e) {
            DebugLogger.debug("ConfigManager", "Failed to auto-update config.yml", e);
            plugin.logWarning("Failed to auto-update config.yml");
            e.printStackTrace();
        }
        
        plugin.reloadConfig();
        this.config = plugin.getConfig();
        
        // Update only the 'code:' line in-place so YAML comments remain intact
        int internalVer = YamlConfiguration.loadConfiguration(
                new InputStreamReader(plugin.getResource("config.yml"), StandardCharsets.UTF_8)).getInt("code", 0);
        if (this.config.getInt("code", 0) < internalVer) {
            updateCodeLinePreservingComments(configFile, internalVer);
            plugin.reloadConfig();
            this.config = plugin.getConfig();
        }

        setupConfig();
        setupMessages();
        DebugLogger.debug("ConfigManager", "ConfigManager fully initialized (language=" + config.getString("language", "en") + ")");
    }

    private void updateCodeLinePreservingComments(File configFile, int newCode) {
        try {
            java.nio.file.Path path = configFile.toPath();
            java.util.List<String> lines = java.nio.file.Files.readAllLines(path, StandardCharsets.UTF_8);
            boolean replaced = false;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).trim().startsWith("code:")) {
                    lines.set(i, "code: " + newCode);
                    replaced = true;
                    break;
                }
            }
            if (replaced) {
                java.nio.file.Files.write(path, lines, StandardCharsets.UTF_8);
            }
        } catch (java.io.IOException ignored) {}
    }

    public void setupConfig() {
        this.prefix = color(config.getString("prefix", "&8[&bX-Rooms&8] &r"));

        this.useOwnInventory = config.getBoolean("room-settings.use-own-inventory", false);
        this.startCountdown = Math.max(0, config.getInt("room-settings.start-countdown", 3));
        this.barrierMaterial = config.getString("room-settings.barrier-material", "AIR");
        this.restoreOnQuit = config.getBoolean("room-settings.restore-on-quit", true);
        this.entryTitleCooldown = config.getInt("room-settings.entry-title-cooldown", -1);
        this.endDelay = Math.max(0, config.getInt("room-settings.end-delay", 3));
        this.autoResetInterval = config.getInt("schematics.auto-reset-interval", 30);
        
        abilitiesLimits.clear();
        if (config.contains("room-settings.abilities-level-limit")) {
            org.bukkit.configuration.ConfigurationSection section = config.getConfigurationSection("room-settings.abilities-level-limit");
            if (section != null) {
                for (String key : section.getKeys(false)) {
                    abilitiesLimits.put(key.toLowerCase(), section.getInt(key));
                }
            }
        }
    }

    public void setupMessages() {
        String lang = config.getString("language", "en").toLowerCase();
        File messagesFile = new File(plugin.getDataFolder(), "messages/" + lang + ".yml");

        // Ensure at least en.yml and es.yml exist on disk
        if (!new File(plugin.getDataFolder(), "messages/en.yml").exists()) {
            plugin.saveResource("messages/en.yml", false);
        }
        if (!new File(plugin.getDataFolder(), "messages/es.yml").exists()) {
            plugin.saveResource("messages/es.yml", false);
        }

        // Auto-extract bundled language if selected in config.yml (e.g. fr, ja, pt, ru, custom)
        if (!messagesFile.exists() && plugin.getResource("messages/" + lang + ".yml") != null) {
            plugin.saveResource("messages/" + lang + ".yml", false);
        }

        if (messagesFile.exists()) {
            try {
                ConfigUpdater.update(plugin, "messages/" + lang + ".yml", messagesFile);
            } catch (Exception e) {
                plugin.logWarning("Failed to auto-update messages/" + lang + ".yml");
                e.printStackTrace();
            }
        } else {
            plugin.logWarning("Language file messages/" + lang + ".yml not found, falling back to en.yml");
            messagesFile = new File(plugin.getDataFolder(), "messages/en.yml");
            lang = "en";
        }

        // Try to load, fall back to en.yml if corrupt
        YamlConfiguration loaded = null;
        try {
            try {
                loaded = YamlConfiguration.loadConfiguration(new InputStreamReader(new FileInputStream(messagesFile), StandardCharsets.UTF_8));
            } catch (java.io.FileNotFoundException e) {
                loaded = YamlConfiguration.loadConfiguration(messagesFile);
            }
            if (loaded.getKeys(false).isEmpty()) {
                throw new RuntimeException("Empty or corrupt messages file");
            }
        } catch (Exception e) {
            plugin.logWarning("Messages file messages/" + lang + ".yml is corrupt, falling back to en.yml");
            try {
                loaded = YamlConfiguration.loadConfiguration(new InputStreamReader(new FileInputStream(new File(plugin.getDataFolder(), "messages/en.yml")), StandardCharsets.UTF_8));
            } catch (java.io.FileNotFoundException ex) {
                loaded = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "messages/en.yml"));
            }
        }

        this.messages = loaded;
    }

    public String getMessage(String path) {
        return color(prefix + messages.getString(path, "&cMissing message: " + path));
    }

    public String getMessageRaw(String path) {
        return color(messages.getString(path, "&cMissing message: " + path));
    }

    public void sendMessage(org.bukkit.command.CommandSender sender, String path) {
        sender.sendMessage(getMessage(path));
    }

    public void sendMessageRaw(org.bukkit.command.CommandSender sender, String text) {
        sender.sendMessage(color(prefix + text));
    }

    /**
     * Returns a list of all language files that exist on disk in the messages/ folder (without .yml extension).
     */
    public java.util.List<String> getAvailableLanguages() {
        File messagesDir = new File(plugin.getDataFolder(), "messages");
        java.util.List<String> langs = new java.util.ArrayList<>();
        if (messagesDir.exists() && messagesDir.isDirectory()) {
            File[] files = messagesDir.listFiles((dir, name) -> name.endsWith(".yml"));
            if (files != null) {
                for (File f : files) {
                    langs.add(f.getName().replace(".yml", ""));
                }
            }
        }
        return langs;
    }

    /**
     * Force-regenerate a single message file from JAR defaults (overwrites entirely).
     * @return true if the file was regenerated, false if the resource was not found
     */
    public boolean forceNewMessageFile(String lang) {
        String resourcePath = "messages/" + lang + ".yml";
        if (plugin.getResource(resourcePath) == null) return false;
        File file = new File(plugin.getDataFolder(), resourcePath);
        plugin.saveResource(resourcePath, true); // overwrite = true
        DebugLogger.debug("ConfigManager", "Force-regenerated " + resourcePath + " from JAR defaults");
        return true;
    }

    /**
     * Force-update a single message file by adding missing keys from JAR (preserves existing values).
     * @return true if the file was updated, false if the resource was not found
     */
    public boolean forceKeepMessageFile(String lang) {
        String resourcePath = "messages/" + lang + ".yml";
        if (plugin.getResource(resourcePath) == null) return false;
        File file = new File(plugin.getDataFolder(), resourcePath);
        if (!file.exists()) {
            plugin.saveResource(resourcePath, false);
            DebugLogger.debug("ConfigManager", "Force-keep created new file " + resourcePath);
            return true;
        }
        try {
            ConfigUpdater.update(plugin, resourcePath, file);
            DebugLogger.debug("ConfigManager", "Force-keep updated " + resourcePath + " with missing keys");
        } catch (Exception e) {
            DebugLogger.debug("ConfigManager", "Force-keep failed for " + resourcePath, e);
        }
        return true;
    }

    public void setDebugPreservingComments(boolean enabled) {
        File configFile = new File(plugin.getDataFolder(), "config.yml");
        try {
            java.nio.file.Path path = configFile.toPath();
            java.util.List<String> lines = java.nio.file.Files.readAllLines(path, StandardCharsets.UTF_8);
            boolean replaced = false;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).trim().startsWith("debug:")) {
                    lines.set(i, "debug: " + enabled);
                    replaced = true;
                    break;
                }
            }
            if (replaced) {
                java.nio.file.Files.write(path, lines, StandardCharsets.UTF_8);
            }
        } catch (java.io.IOException ignored) {}
        plugin.reloadConfig();
        this.config = plugin.getConfig();
        DebugLogger.setDebug(enabled);
    }

    public void reload() {
        DebugLogger.debug("ConfigManager", "Reloading configuration...");
        plugin.reloadConfig();
        this.config = plugin.getConfig();
        setupConfig();
        setupMessages();
        // Re-sync the unified debug flag (canonical DebugLogger) after a config reload
        DebugLogger.setDebug(config.getBoolean("debug", false));
        DebugLogger.debug("ConfigManager", "Configuration reloaded");
    }

    public String color(String text) {
        return TextUtil.translateColors(text);
    }

    public String setPlaceholders(org.bukkit.entity.Player player, String text) {
        if (text == null) return "";
        return TextUtil.applyPapi(player, text);
    }
}
