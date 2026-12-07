package com.fabian.xrooms.listeners;

import com.fabian.xrooms.XRooms;
import com.fabian.xrooms.models.Room;
import com.fabian.xrooms.models.RoomState;
import com.fabian.xrooms.utils.DebugLogger;
import com.fabian.xapi.scheduler.SchedulerUtil;
import com.fabian.xrooms.utils.WorldEditUtils;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class RoomListener implements Listener {

    private final XRooms plugin;
    private final Map<UUID, Room> currentRooms = new HashMap<>();

    // Internal Timers
    private final Map<Room, Integer> startTimers = new HashMap<>();
    private final Map<Room, Integer> roomTimers = new HashMap<>();

    // Title cooldowns: key = "UUID:roomName", value = timestamp
    private final Map<String, Long> titleCooldowns = new HashMap<>();
    // Suppress entry title briefly when winner remains inside the room after winning
    private final Map<String, Long> postWinSuppress = new HashMap<>();
    // Anti-spam cooldown for movement denial messages
    private final Map<UUID, Long> messageCooldowns = new HashMap<>();

    private Object globalTask;

    public RoomListener(XRooms plugin) {
        this.plugin = plugin;
        startGlobalTask();
    }

    private void startGlobalTask() {
        this.globalTask = SchedulerUtil.runTaskTimer(plugin, () -> {
            for (Room room : plugin.getRoomManager().getAllRooms()) {
                if (room.getState() == RoomState.STARTING) {
                    int left = startTimers.getOrDefault(room, plugin.getConfigManager().getStartCountdown());
                    if (left <= 0) {
                        // Start PVP
                        room.setState(RoomState.ACTIVE);
                        DebugLogger.debug("RoomListener", "Room " + room.getName() + " state -> ACTIVE");
                        startTimers.remove(room);
                        roomTimers.put(room, room.getPvpDuration());
                        room.setRemainingTime(room.getPvpDuration());

                        for (UUID id : new ArrayList<>(room.getAlivePlayers())) {
                            Player p = Bukkit.getPlayer(id);
                            if (p != null && p.isOnline()) {
                                p.sendTitle(plugin.getConfigManager().getMessageRaw("title-fight"), "", 5, 20, 5);
                                playSound(p, "ENTITY_ENDER_DRAGON_GROWL");

                                if (!plugin.getConfigManager().isUseOwnInventory()) {
                                    plugin.getInventoryManager().saveAndClearInventory(p);
                                    giveEquipment(p, room);
                                }
                                applyEffects(p, room);
                            }
                        }
                    } else {
                        room.setRemainingTime(left);
                        for (UUID id : new ArrayList<>(room.getAlivePlayers())) {
                            Player p = Bukkit.getPlayer(id);
                            if (p != null && p.isOnline()) {
                                p.sendTitle(plugin.getConfigManager().getMessageRaw("title-countdown")
                                        .replace("{time}", String.valueOf(left)), "", 5, 20, 5);
                                playSound(p, "BLOCK_NOTE_BLOCK_PLING");
                            }
                        }
                        startTimers.put(room, left - 1);
                    }
                } else if (room.getState() == RoomState.ACTIVE && room.getPvpDuration() > 0) {
                    int left = roomTimers.getOrDefault(room, room.getPvpDuration());
                    room.setRemainingTime(Math.max(0, left));
                    if (left <= 0) {
                        endRoom(room);
                    } else {
                        String msg = plugin.getConfigManager().getMessage("actionbar-pvp-ends")
                                .replace("{time}", String.valueOf(left));
                        for (UUID id : new ArrayList<>(room.getAlivePlayers())) {
                            Player p = Bukkit.getPlayer(id);
                            if (p != null && p.isOnline()) {
                                sendActionBar(p, msg);
                            }
                        }
                        roomTimers.put(room, left - 1);
                    }
                }
            }
        }, 20L, 20L);
    }

    private void giveEquipment(Player p, Room room) {
        PlayerInventory inv = p.getInventory();
        for (ItemStack item : room.getEquipment()) {
            if (item == null || item.getType() == Material.AIR) continue;
            ItemStack clone = item.clone();
            String typeName = clone.getType().name();

            if (typeName.endsWith("_HELMET") && isEmpty(inv.getHelmet())) {
                inv.setHelmet(clone);
            } else if (typeName.endsWith("_CHESTPLATE") && isEmpty(inv.getChestplate())) {
                inv.setChestplate(clone);
            } else if (typeName.endsWith("_LEGGINGS") && isEmpty(inv.getLeggings())) {
                inv.setLeggings(clone);
            } else if (typeName.endsWith("_BOOTS") && isEmpty(inv.getBoots())) {
                inv.setBoots(clone);
            } else {
                Map<Integer, ItemStack> overflow = inv.addItem(clone);
                for (ItemStack leftover : overflow.values()) {
                    if (leftover != null && leftover.getType() != Material.AIR) {
                        p.getWorld().dropItemNaturally(p.getLocation(), leftover);
                    }
                }
            }
        }
        p.updateInventory();
    }

    private void giveRewards(Player p, Room room) {
        if (room.getRewards() == null || room.getRewards().isEmpty()) return;
        for (ItemStack reward : room.getRewards()) {
            if (reward == null || reward.getType() == Material.AIR) continue;
            Map<Integer, ItemStack> overflow = p.getInventory().addItem(reward.clone());
            for (ItemStack leftover : overflow.values()) {
                if (leftover != null && leftover.getType() != Material.AIR) {
                    p.getWorld().dropItemNaturally(p.getLocation(), leftover);
                }
            }
        }
        p.updateInventory();
    }

    private boolean isEmpty(ItemStack item) {
        return item == null || item.getType() == Material.AIR;
    }

    private void sendActionBar(Player p, String msg) {
        String colored = ChatColor.translateAlternateColorCodes('&', msg);
        try {
            Class<?> componentClass = Class.forName("net.kyori.adventure.text.Component");
            Object component = Class.forName("net.kyori.adventure.text.TextComponent")
                    .getMethod("text", String.class).invoke(null, colored);
            p.getClass().getMethod("sendActionBar", componentClass).invoke(p, component);
        } catch (Exception e) {
            try {
                Object chatMessageType = Class.forName("net.md_5.bungee.api.ChatMessageType")
                        .getEnumConstants()[3]; // ACTION_BAR
                Object textComponent = Class.forName("net.md_5.bungee.api.chat.TextComponent")
                        .getConstructor(String.class).newInstance(colored);
                p.getClass().getMethod("sendActionBar", chatMessageType.getClass(),
                        Class.forName("net.md_5.bungee.api.chat.BaseComponent[]"))
                        .invoke(p, chatMessageType, new Object[]{textComponent});
            } catch (Exception ignored) {}
        }
    }

    private void playSound(Player p, String soundName) {
        if (soundName == null || soundName.isEmpty()) return;
        Sound sound = resolveSound(soundName);
        if (sound != null) {
            p.playSound(p.getLocation(), sound, 1.0f, 1.0f);
        } else {
            DebugLogger.debug("RoomListener", "Unknown sound: " + soundName);
        }
    }

    private Sound resolveSound(String soundName) {
        String normalized = soundName.trim().toLowerCase(Locale.ROOT).replace("_", ".");
        try {
            NamespacedKey key = NamespacedKey.minecraft(normalized);
            Sound regSound = Registry.SOUNDS.get(key);
            if (regSound != null) return regSound;
        } catch (Throwable ignored) {}

        try {
            return Sound.valueOf(soundName.trim().toUpperCase(Locale.ROOT));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private void sendDeniedMessage(Player p, String msgKey, Room room) {
        long now = System.currentTimeMillis();
        Long last = messageCooldowns.get(p.getUniqueId());
        if (last != null && (now - last) < 1500L) {
            return;
        }
        messageCooldowns.put(p.getUniqueId(), now);
        String msg = plugin.getConfigManager().getMessage(msgKey);
        if (room != null) {
            msg = msg.replace("{max}", String.valueOf(room.getMaxPlayers()));
        }
        p.sendMessage(msg);
    }

    private void showBarrierBlock(Player p, Location targetLoc) {
        if (targetLoc == null || targetLoc.getWorld() == null) return;
        String matName = plugin.getConfigManager().getBarrierMaterial();
        if (matName == null || matName.equalsIgnoreCase("AIR") || matName.isEmpty()) return;
        Material mat = Material.matchMaterial(matName);
        if (mat == null || !mat.isBlock()) return;

        Location blockLoc = targetLoc.getBlock().getLocation();
        if (blockLoc.getBlock().getType() != Material.AIR) return;

        try {
            p.sendBlockChange(blockLoc, Bukkit.createBlockData(mat));
            SchedulerUtil.runRegionDelayed(plugin, blockLoc, () -> {
                if (p.isOnline() && blockLoc.getWorld() != null) {
                    p.sendBlockChange(blockLoc, blockLoc.getBlock().getBlockData());
                }
            }, 30L);
        } catch (Throwable ignored) {}
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        Location to = e.getTo();
        if (to == null) return;
        if (e.getFrom().getBlockX() == to.getBlockX() &&
            e.getFrom().getBlockY() == to.getBlockY() &&
            e.getFrom().getBlockZ() == to.getBlockZ()) return;

        handleMovement(e.getPlayer(), to, e);
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent e) {
        Location to = e.getTo();
        if (to == null) return;
        handleMovement(e.getPlayer(), to, e);
    }

    private void handleMovement(Player p, Location to, org.bukkit.event.Cancellable e) {
        Room room = plugin.getRoomManager().getRoomAt(to);
        Room previous = currentRooms.get(p.getUniqueId());

        if (room != null && previous == null) {
            DebugLogger.debug("RoomListener", p.getName() + " entering room " + room.getName() + " (state=" + room.getState() + ")");
            if (room.getState() != RoomState.WAITING) {
                sendDeniedMessage(p, "pvp-already-started", room);
                showBarrierBlock(p, to);
                e.setCancelled(true);
                return;
            }
            if (!plugin.getPermissionManager().canEnter(p, room)) {
                sendDeniedMessage(p, "no-permission", room);
                showBarrierBlock(p, to);
                e.setCancelled(true);
                return;
            }
            if (room.getAlivePlayers().size() >= room.getMaxPlayers()) {
                sendDeniedMessage(p, "room-full", room);
                showBarrierBlock(p, to);
                e.setCancelled(true);
                return;
            }
            enterRoomRegion(p, room);
        } else if (room == null && previous != null) {
            DebugLogger.debug("RoomListener", p.getName() + " leaving room " + previous.getName() + " (state=" + previous.getState() + ")");
            if (previous.getState() != RoomState.WAITING) {
                sendDeniedMessage(p, "cannot-escape", previous);
                showBarrierBlock(p, to);
                e.setCancelled(true);
                return;
            }
            leaveRoomRegion(p, previous);
        } else if (room != null && !room.getName().equals(previous.getName())) {
            if (previous.getState() != RoomState.WAITING || room.getState() != RoomState.WAITING) {
                sendDeniedMessage(p, "cannot-escape", previous);
                showBarrierBlock(p, to);
                e.setCancelled(true);
                return;
            }
            leaveRoomRegion(p, previous);
            enterRoomRegion(p, room);
        }
    }

    private void enterRoomRegion(Player p, Room room) {
        currentRooms.put(p.getUniqueId(), room);
        if (!room.getAlivePlayers().contains(p.getUniqueId())) {
            room.getAlivePlayers().add(p.getUniqueId());
        }
        DebugLogger.debug("RoomListener", p.getName() + " entered room " + room.getName() + " (players=" + room.getAlivePlayers().size() + "/" + room.getMaxPlayers() + ")");

        String key = p.getUniqueId() + ":" + room.getName();
        long now = System.currentTimeMillis();
        Long suppressedUntil = postWinSuppress.get(key);
        boolean suppressed = suppressedUntil != null && now < suppressedUntil;
        if (suppressedUntil != null && now >= suppressedUntil) {
            postWinSuppress.remove(key);
        }

        int cooldown = plugin.getConfigManager().getEntryTitleCooldown();
        boolean showTitle = !suppressed;
        if (showTitle && cooldown > 0) {
            Long lastShown = titleCooldowns.get(key);
            if (lastShown != null && (now - lastShown) < (cooldown * 1000L)) {
                showTitle = false;
            } else {
                titleCooldowns.put(key, now);
            }
        }

        if (showTitle) {
            String title = plugin.getConfigManager().color(room.getEntryTitle().replace("{name}", room.getDisplayName()));
            String subtitle = plugin.getConfigManager().color(room.getEntrySubtitle().replace("{name}", room.getDisplayName()));
            p.sendTitle(title, subtitle, 10, 40, 10);
            playSound(p, room.getEntrySound());
        }

        if (room.getState() == RoomState.WAITING && room.getAlivePlayers().size() >= room.getMinPlayers()) {
            room.setState(RoomState.STARTING);
            int countdown = plugin.getConfigManager().getStartCountdown();
            startTimers.put(room, countdown);
            room.setRemainingTime(countdown);
        }
    }

    private void leaveRoomRegion(Player p, Room room) {
        currentRooms.remove(p.getUniqueId());
        room.getAlivePlayers().remove(p.getUniqueId());
        DebugLogger.debug("RoomListener", p.getName() + " left room " + room.getName() + " (players=" + room.getAlivePlayers().size() + ")");
        clearEffectsAndFly(p);
    }

    private void clearEffectsAndFly(Player p) {
        removePotion(p, "INCREASE_DAMAGE", "STRENGTH");
        removePotion(p, "SPEED", "SPEED");
        removePotion(p, "DAMAGE_RESISTANCE", "RESISTANCE");
        removePotion(p, "FAST_DIGGING", "HASTE");
        removePotion(p, "REGENERATION", "REGENERATION");
        removePotion(p, "FIRE_RESISTANCE", "FIRE_RESISTANCE");
        removePotion(p, "JUMP", "JUMP");
        removePotion(p, "SATURATION", "SATURATION");
        removePotion(p, "ABSORPTION", "ABSORPTION");

        if (p.getGameMode() != org.bukkit.GameMode.CREATIVE && p.getGameMode() != org.bukkit.GameMode.SPECTATOR) {
            p.setAllowFlight(false);
            p.setFlying(false);
        }
    }

    private void applyEffects(Player p, Room room) {
        Map<String, Integer> ab = room.getAbilities();
        if (ab.getOrDefault("strength", 0) > 0) applyPotion(p, "INCREASE_DAMAGE", "STRENGTH", ab.get("strength") - 1);
        if (ab.getOrDefault("speed", 0) > 0) applyPotion(p, "SPEED", "SPEED", ab.get("speed") - 1);
        if (ab.getOrDefault("resistance", 0) > 0) applyPotion(p, "DAMAGE_RESISTANCE", "RESISTANCE", ab.get("resistance") - 1);
        if (ab.getOrDefault("haste", 0) > 0) applyPotion(p, "FAST_DIGGING", "HASTE", ab.get("haste") - 1);
        if (ab.getOrDefault("regeneration", 0) > 0) applyPotion(p, "REGENERATION", "REGENERATION", ab.get("regeneration") - 1);
        if (ab.getOrDefault("fire_resistance", 0) > 0) applyPotion(p, "FIRE_RESISTANCE", "FIRE_RESISTANCE", ab.get("fire_resistance") - 1);
        if (ab.getOrDefault("jump", 0) > 0) applyPotion(p, "JUMP", "JUMP", ab.get("jump") - 1);
        if (ab.getOrDefault("saturation", 0) > 0) applyPotion(p, "SATURATION", "SATURATION", ab.get("saturation") - 1);
        if (ab.getOrDefault("absorption", 0) > 0) applyPotion(p, "ABSORPTION", "ABSORPTION", ab.get("absorption") - 1);
        if (ab.containsKey("fly") && ab.get("fly") > 0) p.setAllowFlight(true);
    }

    @SuppressWarnings("deprecation")
    private void applyPotion(Player p, String legacyName, String modernName, int amplifier) {
        org.bukkit.potion.PotionEffectType type = org.bukkit.potion.PotionEffectType.getByName(modernName);
        if (type == null) type = org.bukkit.potion.PotionEffectType.getByName(legacyName);
        if (type != null) p.addPotionEffect(new org.bukkit.potion.PotionEffect(type, Integer.MAX_VALUE, amplifier));
    }

    @SuppressWarnings("deprecation")
    private void removePotion(Player p, String legacyName, String modernName) {
        org.bukkit.potion.PotionEffectType type = org.bukkit.potion.PotionEffectType.getByName(modernName);
        if (type == null) type = org.bukkit.potion.PotionEffectType.getByName(legacyName);
        if (type != null) p.removePotionEffect(type);
    }

    private void endRoom(Room room) {
        if (room.getState() == RoomState.ENDING) return;
        room.setState(RoomState.ENDING);
        room.setRemainingTime(-1);
        DebugLogger.debug("RoomListener", "Room " + room.getName() + " state -> ENDING (players alive=" + room.getAlivePlayers().size() + ")");
        roomTimers.remove(room);
        startTimers.remove(room);

        List<UUID> clone = new ArrayList<>(room.getAlivePlayers());
        boolean isWinner = clone.size() == 1;

        for (UUID id : clone) {
            Player p = Bukkit.getPlayer(id);
            if (p != null && p.isOnline()) {
                p.sendMessage(plugin.getConfigManager().getMessage("pvp-ended"));
            }
        }

        long delayTicks = plugin.getConfigManager().getEndDelay() * 20L;

        SchedulerUtil.runTaskLater(plugin, () -> {
            for (UUID id : clone) {
                Player p = Bukkit.getPlayer(id);
                if (p != null && p.isOnline() && currentRooms.get(p.getUniqueId()) == room) {
                    leaveRoomRegion(p, room);
                    if (!plugin.getConfigManager().isUseOwnInventory()) {
                        plugin.getInventoryManager().restoreInventory(p);
                    }

                    if (isWinner) {
                        giveRewards(p, room);
                        if (room.getWinnerLocation() != null) {
                            SchedulerUtil.teleport(p, room.getWinnerLocation());
                        } else {
                            // Suppress immediate title spam when the winner stays inside the room
                            postWinSuppress.put(p.getUniqueId() + ":" + room.getName(), System.currentTimeMillis() + 5000L);
                        }
                    } else {
                        SchedulerUtil.teleport(p, p.getWorld().getSpawnLocation());
                    }
                }
            }

            if (room.isSchematicEnabled()) {
                WorldEditUtils.pasteSchematic(plugin, room, success -> finishRoomReset(room));
            } else {
                finishRoomReset(room);
            }
        }, delayTicks);
    }

    private void finishRoomReset(Room room) {
        room.getAlivePlayers().clear();
        room.setRemainingTime(-1);
        room.setState(RoomState.WAITING);
        DebugLogger.debug("RoomListener", "Room " + room.getName() + " state -> WAITING");
    }

    private void checkEndGame(Room room) {
        if (room.getState() == RoomState.ACTIVE && room.getAlivePlayers().size() <= 1) {
            endRoom(room);
        } else if (room.getState() == RoomState.STARTING && room.getAlivePlayers().size() < room.getMinPlayers()) {
            room.setState(RoomState.WAITING);
            room.setRemainingTime(-1);
            DebugLogger.debug("RoomListener", "Room " + room.getName() + " state -> WAITING (below min players during start)");
            startTimers.remove(room);
            for (UUID id : new ArrayList<>(room.getAlivePlayers())) {
                Player p = Bukkit.getPlayer(id);
                if (p != null && p.isOnline()) {
                    p.sendMessage(plugin.getConfigManager().getMessage("pvp-cancelled"));
                }
            }
        }
    }

    /**
     * Cleanly terminates active rooms and restores player states (on reload or plugin disable).
     */
    public void shutdown() {
        if (globalTask != null) {
            SchedulerUtil.cancelTask(globalTask);
            globalTask = null;
        }
        for (Map.Entry<UUID, Room> entry : new ArrayList<>(currentRooms.entrySet())) {
            Player p = Bukkit.getPlayer(entry.getKey());
            Room room = entry.getValue();
            if (p != null && p.isOnline()) {
                clearEffectsAndFly(p);
                if (room != null && room.getState() != RoomState.WAITING && !plugin.getConfigManager().isUseOwnInventory()) {
                    plugin.getInventoryManager().restoreInventory(p);
                }
            }
        }
        for (Room room : plugin.getRoomManager().getAllRooms()) {
            room.getAlivePlayers().clear();
            room.setRemainingTime(-1);
            room.setState(RoomState.WAITING);
        }
        currentRooms.clear();
        startTimers.clear();
        roomTimers.clear();
        messageCooldowns.clear();
        postWinSuppress.clear();
    }

    public void reload() {
        shutdown();
        startGlobalTask();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        // Recover orphaned backup inventory if the server crashed while the player was in a match
        if (!currentRooms.containsKey(p.getUniqueId())
                && !plugin.getConfigManager().isUseOwnInventory()
                && plugin.getInventoryManager().hasBackup(p)) {
            DebugLogger.debug("RoomListener", "Restoring orphaned backup inventory for " + p.getName() + " on join");
            plugin.getInventoryManager().restoreInventory(p);
            clearEffectsAndFly(p);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        messageCooldowns.remove(p.getUniqueId());
        Room room = currentRooms.remove(p.getUniqueId());
        if (room != null) {
            DebugLogger.debug("RoomListener", p.getName() + " quit while in room " + room.getName() + " (state=" + room.getState() + ")");
            room.getAlivePlayers().remove(p.getUniqueId());
            clearEffectsAndFly(p);

            if (room.getState() != RoomState.WAITING) {
                if (!plugin.getConfigManager().isUseOwnInventory()) {
                    if (plugin.getConfigManager().isRestoreOnQuit()) {
                        plugin.getInventoryManager().restoreInventory(p);
                    } else {
                        // Combat-logging penalty: clear kit so it cannot be kept on reconnect, and delete backup
                        plugin.getInventoryManager().clearPlayerInventory(p);
                        plugin.getInventoryManager().deleteBackup(p);
                    }
                }
                checkEndGame(room);
            }
        }
    }

    @EventHandler
    public void onKill(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Room room = currentRooms.get(victim.getUniqueId());
        if (room != null && room.getState() == RoomState.ACTIVE) {
            if (!plugin.getConfigManager().isUseOwnInventory()) {
                e.getDrops().clear();
            }

            Player killer = victim.getKiller();
            if (killer != null) {
                playSound(killer, room.getKillSound());
            }

            room.getAlivePlayers().remove(victim.getUniqueId());
            checkEndGame(room);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Room room = currentRooms.get(p.getUniqueId());
        if (room != null) {
            leaveRoomRegion(p, room);
            if (!plugin.getConfigManager().isUseOwnInventory()) {
                plugin.getInventoryManager().restoreInventory(p);
            }
            e.setRespawnLocation(p.getWorld().getSpawnLocation());
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Player p = (Player) e.getEntity();
        Room room = currentRooms.get(p.getUniqueId());
        if (room != null && room.getState() != RoomState.ACTIVE) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityDamageByEntity(EntityDamageByEntityEvent e) {
        Player attacker = null;
        if (e.getDamager() instanceof Player) {
            attacker = (Player) e.getDamager();
        } else if (e.getDamager() instanceof Projectile) {
            Projectile proj = (Projectile) e.getDamager();
            if (proj.getShooter() instanceof Player) {
                attacker = (Player) proj.getShooter();
            }
        }
        if (attacker != null) {
            Room attackerRoom = currentRooms.get(attacker.getUniqueId());
            if (attackerRoom != null && attackerRoom.getState() != RoomState.ACTIVE) {
                e.setCancelled(true);
            }
        }
    }
}