package com.fabian.xrooms.menus;

import com.fabian.xapi.menu.Menu;
import com.fabian.xrooms.XRooms;
import com.fabian.xrooms.models.Room;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public class EquipmentViewMenu extends Menu {

    private final XRooms xrooms;
    private final Room room;
    private final boolean fromCommand;

    public EquipmentViewMenu(Room room, boolean fromCommand) {
        super(XRooms.getInstance());
        this.xrooms = XRooms.getInstance();
        this.room = room;
        this.fromCommand = fromCommand;
    }

    @Override
    public String getTitle() {
        return xrooms.getConfigManager().getMessageRaw("edit-gui-title").replace("{name}", room.getDisplayName());
    }

    @Override
    public int getSize() {
        return 54;
    }

    @Override
    public void handleClick(InventoryClickEvent e) {
        if (e.getCurrentItem() == null) return;
        if (e.getSlot() == 49) {
            Player p = (Player) e.getWhoClicked();
            if (fromCommand) {
                p.closeInventory();
            } else {
                new EquipmentSelectionMenu(room).open(p);
            }
        }
    }

    @Override
    public void setMenuItems() {
        xrooms.getDebugLogger().debug("EquipmentViewMenu", "Opening equipment view for room " + room.getName());
        for (int i = 45; i < 54; i++) {
            inventory.setItem(i, createItem(Material.BLACK_STAINED_GLASS_PANE, " ", (List<String>) null));
        }

        List<ItemStack> equipment = room.getEquipment();
        if (equipment != null) {
            for (int i = 0; i < Math.min(equipment.size(), 45); i++) {
                inventory.setItem(i, equipment.get(i));
            }
        }

        inventory.setItem(49, createItem(Material.BARRIER,
                xrooms.getConfigManager().getMessageRaw("gui-close"), (List<String>) null));
    }
}