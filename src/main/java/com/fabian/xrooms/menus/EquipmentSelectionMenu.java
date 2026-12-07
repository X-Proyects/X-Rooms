package com.fabian.xrooms.menus;

import com.fabian.xapi.menu.Menu;
import com.fabian.xrooms.XRooms;
import com.fabian.xrooms.models.Room;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Arrays;
import java.util.List;

public class EquipmentSelectionMenu extends Menu {

    private final XRooms xrooms;
    private final Room room;

    public EquipmentSelectionMenu(Room room) {
        super(XRooms.getInstance());
        this.xrooms = XRooms.getInstance();
        this.room = room;
    }

    @Override
    public String getTitle() {
        return xrooms.getConfigManager().getMessageRaw("gui-equipment-selection");
    }

    @Override
    public int getSize() {
        return 27;
    }

    @Override
    public void handleClick(InventoryClickEvent e) {
        if (e.getCurrentItem() == null) return;
        Player p = (Player) e.getWhoClicked();

        switch (e.getSlot()) {
            case 11: // View
                new EquipmentViewMenu(room, false).open(p);
                break;
            case 15: // Edit
                new StorageMenu(room, "equipment").open(p);
                break;
            case 22: // Back
                new RoomEditMenu(room).open(p);
                break;
        }
    }

    @Override
    public void setMenuItems() {
        xrooms.getDebugLogger().debug("EquipmentSelectionMenu", "Opening equipment selection for room " + room.getName());
        fillBorder(createItem(Material.BLACK_STAINED_GLASS_PANE, " ", (List<String>) null));

        inventory.setItem(11, createItem(Material.BOOK,
                xrooms.getConfigManager().getMessageRaw("gui-view-equipment"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-view-equipment-lore"))));

        inventory.setItem(15, createItem(Material.ANVIL,
                xrooms.getConfigManager().getMessageRaw("gui-edit-equipment"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-edit-equipment-lore"))));

        inventory.setItem(22, createItem(Material.ARROW,
                xrooms.getConfigManager().getMessageRaw("gui-back"), (List<String>) null));
    }
}