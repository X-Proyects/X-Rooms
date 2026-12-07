package com.fabian.xrooms.managers;

import com.fabian.xrooms.XRooms;
import com.fabian.xrooms.utils.DebugLogger;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class InventoryManager {

    private final XRooms plugin;
    private final File playersFolder;

    public InventoryManager(XRooms plugin) {
        this.plugin = plugin;
        this.playersFolder = new File(plugin.getDataFolder(), "players");
        if (!playersFolder.exists()) {
            playersFolder.mkdirs();
        }
    }

    public void saveAndClearInventory(Player p) {
        DebugLogger.debug("InventoryManager", "Saving and clearing inventory for " + p.getName());
        File file = new File(playersFolder, p.getUniqueId().toString() + ".yml");
        FileConfiguration config = new YamlConfiguration();

        config.set("storage", Arrays.asList(p.getInventory().getStorageContents()));
        config.set("armor", Arrays.asList(p.getInventory().getArmorContents()));
        config.set("offhand", p.getInventory().getItemInOffHand());

        try {
            config.save(file);
        } catch (IOException e) {
            plugin.logError("Could not save inventory for player " + p.getName());
            e.printStackTrace();
        }

        clearPlayerInventory(p);
    }

    public void clearPlayerInventory(Player p) {
        p.getInventory().clear();
        p.getInventory().setArmorContents(new ItemStack[4]);
        p.getInventory().setItemInOffHand(null);
        p.updateInventory();
    }

    public boolean hasBackup(Player p) {
        File file = new File(playersFolder, p.getUniqueId().toString() + ".yml");
        return file.exists();
    }

    public void restoreInventory(Player p) {
        File file = new File(playersFolder, p.getUniqueId().toString() + ".yml");
        if (!file.exists()) return;
        DebugLogger.debug("InventoryManager", "Restoring inventory for " + p.getName());

        FileConfiguration config = YamlConfiguration.loadConfiguration(file);

        if (config.contains("storage")) {
            List<?> raw = config.getList("storage");
            if (raw != null) {
                List<ItemStack> storage = deserializeItemList(raw);
                int expected = p.getInventory().getStorageContents().length;
                ItemStack[] sized = new ItemStack[expected];
                for (int i = 0; i < Math.min(expected, storage.size()); i++) {
                    sized[i] = storage.get(i);
                }
                p.getInventory().setStorageContents(sized);
            }
        } else if (config.contains("inventory")) {
            // Backward compatibility with legacy backups
            List<?> raw = config.getList("inventory");
            if (raw != null) {
                List<ItemStack> inv = deserializeItemList(raw);
                int expected = p.getInventory().getContents().length;
                ItemStack[] sized = new ItemStack[expected];
                for (int i = 0; i < Math.min(expected, inv.size()); i++) {
                    sized[i] = inv.get(i);
                }
                p.getInventory().setContents(sized);
            }
        }

        if (config.contains("armor")) {
            List<?> raw = config.getList("armor");
            if (raw != null) {
                List<ItemStack> armor = deserializeItemList(raw);
                ItemStack[] sized = new ItemStack[4];
                for (int i = 0; i < Math.min(4, armor.size()); i++) {
                    sized[i] = armor.get(i);
                }
                p.getInventory().setArmorContents(sized);
            }
        }

        if (config.contains("offhand")) {
            ItemStack offhand = config.getItemStack("offhand");
            p.getInventory().setItemInOffHand(offhand);
        }

        p.updateInventory();
        file.delete();
    }

    public void deleteBackup(Player p) {
        File file = new File(playersFolder, p.getUniqueId().toString() + ".yml");
        if (file.exists()) {
            file.delete();
        }
    }

    @SuppressWarnings("unchecked")
    private List<ItemStack> deserializeItemList(List<?> raw) {
        List<ItemStack> result = new java.util.ArrayList<>();
        for (Object entry : raw) {
            if (entry == null) {
                result.add(null);
            } else if (entry instanceof ItemStack) {
                result.add((ItemStack) entry);
            } else if (entry instanceof Map) {
                try {
                    Object deserialized = org.bukkit.configuration.serialization.ConfigurationSerialization
                            .deserializeObject((Map<String, Object>) entry);
                    if (deserialized instanceof ItemStack) {
                        result.add((ItemStack) deserialized);
                    }
                } catch (Exception ignored) {}
            }
        }
        return result;
    }
}

