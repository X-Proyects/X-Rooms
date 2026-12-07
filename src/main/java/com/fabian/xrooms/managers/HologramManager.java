package com.fabian.xrooms.managers;

import com.fabian.xrooms.XRooms;
import com.fabian.xrooms.models.Room;
import com.fabian.xrooms.models.RoomState;
import com.fabian.xapi.colors.TextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Location;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class HologramManager {

    private final XRooms plugin;
    private boolean dhEnabled;
    private boolean hdEnabled;

    // Track HD holograms by room name to avoid recreating them every update
    private final Map<String, com.gmail.filoghost.holographicdisplays.api.Hologram> hdHolograms = new ConcurrentHashMap<>();

    public HologramManager(XRooms plugin) {
        this.plugin = plugin;
        detectProvider();
    }

    public void detectProvider() {
        String configured = plugin.getConfig().getString("holograms.provider", "AUTO").trim().toUpperCase(Locale.ROOT);
        boolean hasDH = Bukkit.getPluginManager().isPluginEnabled("DecentHolograms");
        boolean hasHD = Bukkit.getPluginManager().isPluginEnabled("HolographicDisplays");

        this.dhEnabled = false;
        this.hdEnabled = false;

        switch (configured) {
            case "DECENTHOLOGRAMS":
            case "DH":
                this.dhEnabled = hasDH;
                break;
            case "HOLOGRAPHICDISPLAYS":
            case "HD":
                this.hdEnabled = hasHD;
                break;
            case "NONE":
            case "DISABLED":
                break;
            case "AUTO":
            default:
                if (hasDH) {
                    this.dhEnabled = true;
                } else if (hasHD) {
                    this.hdEnabled = true;
                }
                break;
        }

        plugin.getDebugLogger().debug("HologramManager", "Provider=" + getProviderName() + " (configured=" + configured + ", DH=" + hasDH + ", HD=" + hasHD + ")");

        if (!"NONE".equals(configured) && !dhEnabled && !hdEnabled) {
            plugin.logWarning("No compatible hologram plugin found (DecentHolograms or HolographicDisplays). Holograms will be disabled.");
        }
    }

    public String getProviderName() {
        if (dhEnabled) return "DecentHolograms";
        if (hdEnabled) return "HolographicDisplays";
        return "None";
    }

    public void updateHolograms() {
        if (!dhEnabled && !hdEnabled) return;
        plugin.getDebugLogger().debug("HologramManager", "Updating holograms for " + plugin.getRoomManager().getAllRooms().size() + " room(s)");
        for (Room room : plugin.getRoomManager().getAllRooms()) {
            if (!room.isHologramEnabled()) {
                removeHologram(room.getName());
                continue;
            }

            Location loc = room.getHologramLocation();
            if (loc == null) {
                loc = getCenter(room);
                if (loc != null) loc.add(0, 3, 0);
            }

            if (loc == null || loc.getWorld() == null) continue;

            List<String> lines = room.getHologramLines();
            if (lines == null || lines.isEmpty()) {
                lines = plugin.getConfig().getStringList("holograms.default-lines");
            }

            String timeStr;
            if ((room.getState() == RoomState.ACTIVE || room.getState() == RoomState.STARTING) && room.getRemainingTime() >= 0) {
                timeStr = room.getRemainingTime() + "s";
            } else {
                timeStr = room.getPvpDuration() == -1 ? "\u221e" : room.getPvpDuration() + "s";
            }

            String playersStr = String.valueOf(plugin.getRoomManager().countPlayersInRoom(room));
            String maxStr = String.valueOf(room.getMaxPlayers());

            List<String> coloredLines = lines.stream()
                    .map(line -> {
                        String replaced = line
                                .replace("{name}", room.getDisplayName())
                                .replace("{players}", playersStr)
                                .replace("{max}", maxStr)
                                .replace("{time}", timeStr);
                        replaced = TextUtil.applyPapi(null, replaced);
                        return plugin.getConfigManager().color(replaced);
                    })
                    .collect(Collectors.toList());

            if (dhEnabled) updateDecentHologram(room.getName(), loc, coloredLines);
            else if (hdEnabled) updateHDHologram(room.getName(), loc, coloredLines);
        }
    }

    public void removeHologram(String name) {
        String id = "xrooms_" + name;
        if (dhEnabled) {
            try {
                eu.decentsoftware.holograms.api.DHAPI.removeHologram(id);
            } catch (NoClassDefFoundError | Exception ignored) {}
        }

        if (hdEnabled) {
            try {
                com.gmail.filoghost.holographicdisplays.api.Hologram existing = hdHolograms.remove(name);
                if (existing != null) {
                    existing.delete();
                }
            } catch (NoClassDefFoundError | Exception ignored) {}
        }
        plugin.getDebugLogger().debug("HologramManager", "Removed hologram for room: " + name);
    }

    private void updateDecentHologram(String name, Location loc, List<String> lines) {
        try {
            String id = "xrooms_" + name;
            eu.decentsoftware.holograms.api.holograms.Hologram holo = eu.decentsoftware.holograms.api.DHAPI.getHologram(id);
            if (holo == null) {
                eu.decentsoftware.holograms.api.DHAPI.createHologram(id, loc, lines);
            } else {
                eu.decentsoftware.holograms.api.DHAPI.setHologramLines(holo, lines);
                eu.decentsoftware.holograms.api.DHAPI.moveHologram(holo, loc);
            }
        } catch (NoClassDefFoundError | Exception e) {
            // DecentHolograms not actually present or API changed
        }
    }

    private void updateHDHologram(String name, Location loc, List<String> lines) {
        try {
            com.gmail.filoghost.holographicdisplays.api.Hologram existing = hdHolograms.get(name);

            if (existing != null && !existing.isDeleted()) {
                if (existing.getWorld() == null || !existing.getWorld().equals(loc.getWorld())
                        || existing.getLocation().distanceSquared(loc) > 0.01) {
                    existing.teleport(loc);
                }
                existing.clearLines();
                for (String text : lines) {
                    existing.appendTextLine(text);
                }
                return;
            }

            com.gmail.filoghost.holographicdisplays.api.Hologram holo =
                    com.gmail.filoghost.holographicdisplays.api.HologramsAPI.createHologram(plugin, loc);
            for (String text : lines) {
                holo.appendTextLine(text);
            }
            hdHolograms.put(name, holo);
        } catch (NoClassDefFoundError | Exception e) {
            // HolographicDisplays not actually present
        }
    }

    /**
     * Clean up all tracked HD holograms (call on disable/reload).
     */
    public void cleanup() {
        for (Map.Entry<String, com.gmail.filoghost.holographicdisplays.api.Hologram> entry : hdHolograms.entrySet()) {
            try {
                entry.getValue().delete();
            } catch (Exception ignored) {}
        }
        hdHolograms.clear();
        plugin.getDebugLogger().debug("HologramManager", "All HD holograms cleaned up");
    }

    private Location getCenter(Room room) {
        org.bukkit.World world = Bukkit.getWorld(room.getWorldName());
        if (world == null) return null;
        return new Location(world,
                (room.getMinX() + room.getMaxX()) / 2,
                room.getMinY(),
                (room.getMinZ() + room.getMaxZ()) / 2);
    }
}