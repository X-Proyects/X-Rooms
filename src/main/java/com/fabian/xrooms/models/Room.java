package com.fabian.xrooms.models;

import lombok.Data;
import com.fabian.xrooms.utils.DebugLogger;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import java.util.UUID;

@Data
public class Room {
    private final String name;
    private String displayName;
    private String permission;
    private boolean requirePermission = false;
    private int minPlayers = 2;
    private int maxPlayers = 10;
    private int pvpDuration = -1; // -1 = Unlimited
    
    // State
    private RoomState state = RoomState.WAITING;
    private List<UUID> alivePlayers = new ArrayList<>();
    private int remainingTime = -1;
    
    // Region
    private String worldName;
    private double minX, minY, minZ;
    private double maxX, maxY, maxZ;

    // Hologram
    private org.bukkit.Location hologramLocation;
    private List<String> hologramLines = new java.util.ArrayList<>();
    private boolean hologramEnabled = true;
    
    // Schematics
    private boolean schematicEnabled = false;

    // Sounds (XSeries sound names)
    private String entrySound = "ENTITY_PLAYER_LEVELUP";
    private String killSound = "ENTITY_EXPERIENCE_ORB_PICKUP";
    
    // Visuals
    private String entryTitle = "&b&l{name}";
    private String entrySubtitle = "&fWelcome to the room!";
    
    // Teleport Locations
    private org.bukkit.Location winnerLocation;
    
    // Data
    private List<ItemStack> rewards = new ArrayList<>();
    private List<ItemStack> equipment = new ArrayList<>();
    private Map<String, Integer> abilities = new HashMap<>(); // name -> level (0 = off)

    public Room(String name) {
        this.name = name;
        this.displayName = name;
    }

    public boolean isInside(Location loc) {
        if (loc == null || loc.getWorld() == null || worldName == null) return false;
        if (!loc.getWorld().getName().equals(worldName)) return false;
        int bx = loc.getBlockX();
        int by = loc.getBlockY();
        int bz = loc.getBlockZ();
        return bx >= Math.floor(minX) && bx <= Math.floor(maxX) &&
               by >= Math.floor(minY) && by <= Math.floor(maxY) &&
               bz >= Math.floor(minZ) && bz <= Math.floor(maxZ);
    }

    public void setState(RoomState state) {
        DebugLogger.debug("Room", "Room '" + name + "' state changed: " + this.state + " -> " + state);
        this.state = state;
    }
}
