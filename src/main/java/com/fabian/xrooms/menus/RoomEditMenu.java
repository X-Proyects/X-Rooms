package com.fabian.xrooms.menus;

import com.fabian.xapi.menu.Menu;
import com.fabian.xrooms.XRooms;
import com.fabian.xrooms.models.Room;
import com.fabian.xrooms.utils.WorldEditUtils;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Arrays;
import java.util.List;

public class RoomEditMenu extends Menu {

    private final XRooms xrooms;
    private final Room room;

    public RoomEditMenu(Room room) {
        super(XRooms.getInstance());
        this.xrooms = XRooms.getInstance();
        this.room = room;
    }

    @Override
    public String getTitle() {
        return xrooms.getConfigManager().getMessageRaw("edit-gui-title").replace("{name}", room.getDisplayName());
    }

    @Override
    public int getSize() {
        return 45;
    }

    @Override
    public void handleClick(InventoryClickEvent e) {
        if (e.getCurrentItem() == null) return;
        Player p = (Player) e.getWhoClicked();
        xrooms.getDebugLogger().debug("RoomEditMenu", p.getName() + " clicked slot " + e.getSlot() + " in edit menu for room " + room.getName());

        switch (e.getSlot()) {
            case 10: // Rename
                xrooms.getChatInputManager().requestInput(p, xrooms.getConfigManager().getMessageRaw("chat-rename-prompt"), input -> {
                    room.setDisplayName(input);
                    xrooms.getRoomManager().saveRoom(room);
                    p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                    this.open(p);
                }, () -> this.open(p));
                break;
            case 12: // Permission (Left = edit custom permission, Right = toggle require-permission)
                if (e.isRightClick()) {
                    room.setRequirePermission(!room.isRequirePermission());
                    xrooms.getRoomManager().saveRoom(room);
                    p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                    new RoomEditMenu(room).open(p);
                } else {
                    xrooms.getChatInputManager().requestInput(p, xrooms.getConfigManager().getMessageRaw("chat-permission-prompt"), input -> {
                        room.setPermission(input.equalsIgnoreCase("none") ? "" : input.trim());
                        xrooms.getRoomManager().saveRoom(room);
                        p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                        this.open(p);
                    }, () -> this.open(p));
                }
                break;
            case 14: // Rewards
                new StorageMenu(room, "rewards", true).open(p);
                break;
            case 16: // Equipment Selection
                new EquipmentSelectionMenu(room).open(p);
                break;
            case 19: // Min Players
                int minP = room.getMinPlayers();
                if (e.isRightClick()) {
                    minP = Math.max(2, minP - 1);
                } else {
                    minP = minP + 1;
                }
                room.setMinPlayers(minP);
                if (room.getMaxPlayers() < minP) {
                    room.setMaxPlayers(minP);
                }
                xrooms.getRoomManager().saveRoom(room);
                new RoomEditMenu(room).open(p);
                break;
            case 20: // Entry Sound
                xrooms.getChatInputManager().requestInput(p, xrooms.getConfigManager().getMessageRaw("chat-entry-sound-prompt"), input -> {
                    room.setEntrySound(input.toUpperCase());
                    xrooms.getRoomManager().saveRoom(room);
                    p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                    this.open(p);
                }, () -> this.open(p));
                break;
            case 22: // Kill Sound
                xrooms.getChatInputManager().requestInput(p, xrooms.getConfigManager().getMessageRaw("chat-kill-sound-prompt"), input -> {
                    room.setKillSound(input.toUpperCase());
                    xrooms.getRoomManager().saveRoom(room);
                    p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                    this.open(p);
                }, () -> this.open(p));
                break;
            case 24: // Update Region
                WorldEditUtils.RegionSelection sel = WorldEditUtils.getSelection(p);
                if (sel == null) {
                    p.sendMessage(xrooms.getConfigManager().getMessage("no-selection"));
                } else {
                    room.setWorldName(sel.world);
                    room.setMinX(Math.min(sel.min.getX(), sel.max.getX()));
                    room.setMinY(Math.min(sel.min.getY(), sel.max.getY()));
                    room.setMinZ(Math.min(sel.min.getZ(), sel.max.getZ()));
                    room.setMaxX(Math.max(sel.min.getX(), sel.max.getX()));
                    room.setMaxY(Math.max(sel.min.getY(), sel.max.getY()));
                    room.setMaxZ(Math.max(sel.min.getZ(), sel.max.getZ()));
                    xrooms.getRoomManager().saveRoom(room);
                    p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                }
                break;
            case 25: // Max Players
                int maxP = room.getMaxPlayers();
                if (e.isRightClick()) {
                    maxP = Math.max(Math.max(2, room.getMinPlayers()), maxP - 1);
                } else {
                    maxP = maxP + 1;
                }
                room.setMaxPlayers(maxP);
                xrooms.getRoomManager().saveRoom(room);
                new RoomEditMenu(room).open(p);
                break;
            case 28: // PVP Duration
                xrooms.getChatInputManager().requestInput(p, xrooms.getConfigManager().getMessageRaw("chat-pvp-duration-prompt"), input -> {
                    try {
                        int dur = Integer.parseInt(input.trim());
                        room.setPvpDuration(dur < 0 ? -1 : dur);
                        xrooms.getRoomManager().saveRoom(room);
                        p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                    } catch (NumberFormatException ex) {
                        p.sendMessage(xrooms.getConfigManager().getMessage("invalid-number"));
                    }
                    this.open(p);
                }, () -> this.open(p));
                break;
            case 30: // Abilities
                new AbilitiesMenu(room).open(p);
                break;
            case 31: // Schematic Reset toggle
                room.setSchematicEnabled(!room.isSchematicEnabled());
                xrooms.getRoomManager().saveRoom(room);
                p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                new RoomEditMenu(room).open(p);
                break;
            case 32: // Winner Location
                room.setWinnerLocation(p.getLocation());
                xrooms.getRoomManager().saveRoom(room);
                p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                new RoomEditMenu(room).open(p);
                break;
            case 34: // Entry Title & Subtitle Menu
                new EntryTitleMenu(room).open(p);
                break;
            case 40: // Back
                new RoomsMenu().open(p);
                break;
        }
    }

    @Override
    public void setMenuItems() {
        fillBorder(createItem(Material.CYAN_STAINED_GLASS_PANE, " ", (List<String>) null));

        inventory.setItem(10, createItem(Material.NAME_TAG,
                xrooms.getConfigManager().getMessageRaw("gui-rename"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-current-value").replace("{value}", room.getDisplayName()))));

        String effectivePerm = (room.getPermission() != null && !room.getPermission().isEmpty())
                ? room.getPermission()
                : "xrooms.player." + room.getName().toLowerCase();
        String permToggleStatus = room.isRequirePermission()
                ? xrooms.getConfigManager().getMessageRaw("status-on")
                : xrooms.getConfigManager().getMessageRaw("status-off");
        inventory.setItem(12, createItem(Material.PAPER,
                xrooms.getConfigManager().getMessageRaw("gui-permission"),
                Arrays.asList(
                        xrooms.getConfigManager().getMessageRaw("gui-perm-info").replace("{perm}", effectivePerm),
                        xrooms.getConfigManager().getMessageRaw("gui-current-value").replace("{value}", permToggleStatus),
                        "",
                        xrooms.getConfigManager().getMessageRaw("gui-perm-controls")
                )));

        inventory.setItem(14, createItem(Material.GOLD_INGOT,
                xrooms.getConfigManager().getMessageRaw("gui-rewards"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-click-to-edit"))));

        inventory.setItem(16, createItem(Material.DIAMOND_SWORD,
                xrooms.getConfigManager().getMessageRaw("gui-equipment"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-click-to-edit"))));

        inventory.setItem(19, createItem(Material.PLAYER_HEAD,
                xrooms.getConfigManager().getMessageRaw("gui-min-players"),
                Arrays.asList(
                        xrooms.getConfigManager().getMessageRaw("gui-current-value").replace("{value}", String.valueOf(room.getMinPlayers())),
                        "",
                        xrooms.getConfigManager().getMessageRaw("gui-ability-left-click"),
                        xrooms.getConfigManager().getMessageRaw("gui-ability-right-click")
                )));

        inventory.setItem(20, createItem(Material.NOTE_BLOCK,
                xrooms.getConfigManager().getMessageRaw("gui-sounds-entry"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-current-value").replace("{value}", room.getEntrySound()))));

        inventory.setItem(22, createItem(Material.SKELETON_SKULL,
                xrooms.getConfigManager().getMessageRaw("gui-sounds-kill"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-current-value").replace("{value}", room.getKillSound()))));

        inventory.setItem(24, createItem(Material.COMPASS,
                xrooms.getConfigManager().getMessageRaw("gui-update-region"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-click-to-edit"))));

        inventory.setItem(25, createItem(Material.ARMOR_STAND,
                xrooms.getConfigManager().getMessageRaw("gui-max-players"),
                Arrays.asList(
                        xrooms.getConfigManager().getMessageRaw("gui-current-value").replace("{value}", String.valueOf(room.getMaxPlayers())),
                        "",
                        xrooms.getConfigManager().getMessageRaw("gui-ability-left-click"),
                        xrooms.getConfigManager().getMessageRaw("gui-ability-right-click")
                )));

        inventory.setItem(28, createItem(Material.CLOCK,
                xrooms.getConfigManager().getMessageRaw("gui-pvp-duration"),
                Arrays.asList(
                        xrooms.getConfigManager().getMessageRaw("gui-current-value").replace("{value}",
                                room.getPvpDuration() == -1 ? "∞" : room.getPvpDuration() + "s"),
                        "",
                        xrooms.getConfigManager().getMessageRaw("gui-click-to-edit")
                )));

        int activeCount = (int) room.getAbilities().values().stream().filter(v -> v > 0).count();
        inventory.setItem(30, createItem(Material.BREWING_STAND,
                xrooms.getConfigManager().getMessageRaw("gui-abilities"),
                Arrays.asList(
                        xrooms.getConfigManager().getMessageRaw("gui-abilities-active").replace("{count}", String.valueOf(activeCount)),
                        "",
                        xrooms.getConfigManager().getMessageRaw("gui-click-to-edit")
                )));

        String schemStatus = room.isSchematicEnabled()
                ? xrooms.getConfigManager().getMessageRaw("status-on")
                : xrooms.getConfigManager().getMessageRaw("status-off");
        inventory.setItem(31, createItem(Material.STRUCTURE_BLOCK,
                xrooms.getConfigManager().getMessageRaw("gui-schematic-reset"),
                Arrays.asList(
                        xrooms.getConfigManager().getMessageRaw("gui-current-value").replace("{value}", schemStatus),
                        "",
                        xrooms.getConfigManager().getMessageRaw("gui-click-to-edit")
                )));

        inventory.setItem(32, createItem(Material.IRON_DOOR,
                xrooms.getConfigManager().getMessageRaw("gui-winner-location"),
                Arrays.asList(
                        xrooms.getConfigManager().getMessageRaw("gui-winner-location-lore"),
                        "",
                        room.getWinnerLocation() != null
                                ? xrooms.getConfigManager().getMessageRaw("gui-winner-set")
                                : xrooms.getConfigManager().getMessageRaw("gui-winner-not-set")
                )));

        inventory.setItem(34, createItem(Material.OAK_SIGN,
                xrooms.getConfigManager().getMessageRaw("gui-entry-titles-editor"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-click-to-edit"))));

        inventory.setItem(40, createItem(Material.ARROW,
                xrooms.getConfigManager().getMessageRaw("gui-back"), (List<String>) null));
    }
}