package com.fabian.xrooms.managers;

import com.fabian.xapi.XAPI;
import com.fabian.xapi.colors.TextUtil;
import com.fabian.xapi.language.LanguageManager;
import com.fabian.xrooms.XRooms;
import lombok.Getter;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Getter
public class ConfigManager {

    private static final String[] SUPPORTED_LANGUAGES = {"en", "es", "fr", "ja", "pt", "ru", "custom"};

    private final XRooms plugin;
    private final com.fabian.xapi.config.ConfigManager xapiConfig;
    private LanguageManager languageManager;
    private FileConfiguration config;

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
        plugin.getDebugLogger().debug("ConfigManager", "Loading config.yml via X-API");
        this.xapiConfig = XAPI.createConfigManager(plugin, "code");
        this.config = xapiConfig.getConfig();

        setupConfig();
        setupMessages();
        plugin.getDebugLogger().debug("ConfigManager", "ConfigManager fully initialized (language=" + config.getString("language", "en") + ")");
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
            ConfigurationSection section = config.getConfigurationSection("room-settings.abilities-level-limit");
            if (section != null) {
                for (String key : section.getKeys(false)) {
                    abilitiesLimits.put(key.toLowerCase(), section.getInt(key));
                }
            }
        }
    }

    public void setupMessages() {
        String lang = config.getString("language", "en").toLowerCase();
        this.languageManager = XAPI.createLanguageManager(
                plugin,
                lang,
                prefix,
                true,
                SUPPORTED_LANGUAGES
        );
    }

    public String getRawTemplate(String path) {
        return languageManager != null ? languageManager.getRawMessage(path) : null;
    }

    public String getMessage(String path) {
        String raw = getRawTemplate(path);
        if (raw == null) {
            return color(prefix + "&cMissing message: " + path);
        }
        return color(prefix + raw);
    }

    public String getMessageRaw(String path) {
        String raw = getRawTemplate(path);
        if (raw == null) {
            return color("&cMissing message: " + path);
        }
        return color(raw);
    }

    public void sendMessage(CommandSender sender, String path) {
        TextUtil.send(sender, getMessage(path));
    }

    public void sendMessageRaw(CommandSender sender, String text) {
        TextUtil.send(sender, color(prefix + text));
    }

    public List<String> getAvailableLanguages() {
        return languageManager.getAvailableLanguages();
    }

    public boolean forceNewMessageFile(String lang) {
        String resourcePath = "messages/" + lang + ".yml";
        if (plugin.getResource(resourcePath) == null) return false;
        if (languageManager != null) {
            languageManager.forceNew(lang);
        }
        plugin.getDebugLogger().debug("ConfigManager", "Force-regenerated " + resourcePath + " from JAR defaults");
        return true;
    }

    public boolean forceKeepMessageFile(String lang) {
        String resourcePath = "messages/" + lang + ".yml";
        if (plugin.getResource(resourcePath) == null) return false;
        if (languageManager != null) {
            languageManager.forceKeep(lang);
        }
        plugin.getDebugLogger().debug("ConfigManager", "Force-keep updated " + resourcePath + " with missing keys");
        return true;
    }

    public void setDebugPreservingComments(boolean enabled) {
        xapiConfig.setValuePreservingComments("debug", enabled);
        this.config = xapiConfig.getConfig();
        plugin.getDebugLogger().setDebug(enabled);
    }

    public void reload() {
        plugin.getDebugLogger().debug("ConfigManager", "Reloading configuration...");
        xapiConfig.reload();
        this.config = xapiConfig.getConfig();
        setupConfig();
        if (this.languageManager != null) {
            String lang = config.getString("language", "en").toLowerCase();
            this.languageManager.reload(lang, prefix);
        } else {
            setupMessages();
        }
        plugin.getDebugLogger().setDebug(config.getBoolean("debug", false));
        plugin.getDebugLogger().debug("ConfigManager", "Configuration reloaded");
    }

    public String color(String text) {
        return TextUtil.translateColors(text);
    }

    public String setPlaceholders(Player player, String text) {
        if (text == null) return "";
        return TextUtil.applyPapi(player, text);
    }
}
