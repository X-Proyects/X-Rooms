package com.fabian.xrooms.menus;

import com.fabian.xrooms.models.Room;
import com.fabian.xrooms.utils.DebugLogger;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RoomsMenu extends Menu {

    private static final int ROOMS_PER_PAGE = 28;
    private final Map<Integer, Room> roomSlots = new HashMap<>();
    private final int page;

    public RoomsMenu() {
        this(0);
    }

    public RoomsMenu(int page) {
        this.page = Math.max(0, page);
    }

    @Override
    public String getMenuName() {
        return plugin.getConfigManager().getMessageRaw("rooms-gui-title");
    }

    @Override
    public int getSlots() {
        return 54;
    }

    @Override
    public void handleMenu(InventoryClickEvent e) {
        Player p = (Player) e.getWhoClicked();

        if (e.getSlot() == 49) {
            p.closeInventory();
            return;
        }

        if (e.getSlot() == 48 && page > 0) {
            new RoomsMenu(page - 1).open(p);
            return;
        }

        if (e.getSlot() == 50 && e.getCurrentItem().getType() == Material.ARROW) {
            new RoomsMenu(page + 1).open(p);
            return;
        }

        if (e.getCurrentItem().getType() == Material.CHEST) {
            Room room = roomSlots.get(e.getSlot());
            if (room != null) {
                new RoomEditMenu(room).open(p);
            }
        }
    }

    @Override
    public void setMenuItems() {
        List<Room> rooms = new ArrayList<>(plugin.getRoomManager().getAllRooms());
        DebugLogger.debug("RoomsMenu", "Opening rooms menu (page=" + page + ") with " + rooms.size() + " room(s)");
        fillBorders(Material.GRAY_STAINED_GLASS_PANE);
        roomSlots.clear();

        int startIndex = page * ROOMS_PER_PAGE;
        int endIndex = Math.min(startIndex + ROOMS_PER_PAGE, rooms.size());

        int slot = 10;
        for (int i = startIndex; i < endIndex; i++) {
            Room room = rooms.get(i);
            if (slot == 17 || slot == 26 || slot == 35 || slot == 44) slot += 2;
            if (slot > 43) break;

            inventory.setItem(slot, createItem(Material.CHEST,
                    "&b" + room.getDisplayName(),
                    Arrays.asList(
                        plugin.getConfigManager().getMessageRaw("gui-room-id").replace("{id}", room.getName()),
                        "",
                        plugin.getConfigManager().getMessageRaw("gui-item-lore")
                    )));
            roomSlots.put(slot, room);
            slot++;
        }

        if (page > 0) {
            inventory.setItem(48, createItem(Material.ARROW,
                    plugin.getConfigManager().getMessageRaw("gui-back"), null));
        }

        inventory.setItem(49, createItem(Material.BARRIER,
                plugin.getConfigManager().getMessageRaw("gui-close"), null));

        if (endIndex < rooms.size()) {
            inventory.setItem(50, createItem(Material.ARROW,
                    plugin.getConfigManager().getMessageRaw("gui-next-page"), null));
        }
    }
}