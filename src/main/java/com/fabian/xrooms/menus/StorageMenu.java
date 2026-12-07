package com.fabian.xrooms.menus;

import com.fabian.xapi.menu.Menu;
import com.fabian.xrooms.XRooms;
import com.fabian.xrooms.models.Room;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

public class StorageMenu extends Menu {

    private final XRooms xrooms;
    private final Room room;
    private final String type; // "rewards" or "equipment"
    private final boolean fromRewards;

    public StorageMenu(Room room, String type) {
        this(room, type, false);
    }

    public StorageMenu(Room room, String type, boolean fromRewards) {
        super(XRooms.getInstance());
        this.xrooms = XRooms.getInstance();
        this.room = room;
        this.type = type;
        this.fromRewards = fromRewards;
    }

    @Override
    public String getTitle() {
        String titleKey = type.equalsIgnoreCase("rewards") ? "gui-edit-rewards-title" : "gui-edit-equipment-title";
        return xrooms.getConfigManager().getMessageRaw(titleKey).replace("{name}", room.getName());
    }

    @Override
    public int getSize() {
        return 54;
    }

    @Override
    public boolean cancelAllClicks() {
        return false;
    }

    @Override
    public boolean isProtectedSlot(int rawSlot) {
        return rawSlot >= 45 && rawSlot < 54;
    }

    @Override
    public void handleClick(InventoryClickEvent e) {
        if (e.getCurrentItem() == null) return;
        Player p = (Player) e.getWhoClicked();

        if (e.getSlot() == 45) { // Cancel
            p.closeInventory();
            if (fromRewards) {
                new RoomEditMenu(room).open(p);
            } else {
                new EquipmentSelectionMenu(room).open(p);
            }
        } else if (e.getSlot() == 53) { // Save
            save(e.getInventory());
            p.closeInventory();
            p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
            if (fromRewards) {
                new RoomEditMenu(room).open(p);
            } else {
                new EquipmentSelectionMenu(room).open(p);
            }
        }
    }

    @Override
    public void setMenuItems() {
        xrooms.getDebugLogger().debug("StorageMenu", "Opening storage menu (type=" + type + ") for room " + room.getName());
        for (int i = 46; i < 53; i++) {
            inventory.setItem(i, createItem(Material.BLACK_STAINED_GLASS_PANE, " ", (List<String>) null));
        }

        List<ItemStack> items = type.equalsIgnoreCase("rewards") ? room.getRewards() : room.getEquipment();
        if (items != null) {
            for (int i = 0; i < Math.min(items.size(), 45); i++) {
                inventory.setItem(i, items.get(i));
            }
        }

        inventory.setItem(45, createItem(Material.RED_WOOL,
                xrooms.getConfigManager().getMessageRaw("gui-button-cancel"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-button-cancel-lore"))));

        inventory.setItem(53, createItem(Material.LIME_WOOL,
                xrooms.getConfigManager().getMessageRaw("gui-button-save"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-button-save-lore"))));
    }

    private void save(Inventory inv) {
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < 45; i++) {
            ItemStack item = inv.getItem(i);
            if (item != null && item.getType() != Material.AIR) {
                items.add(item);
            }
            // Clear saved slots so handleClose() does not refund persisted items
            inv.setItem(i, null);
        }

        if (type.equalsIgnoreCase("rewards")) {
            room.setRewards(items);
        } else {
            room.setEquipment(items);
        }

        xrooms.getRoomManager().saveRoom(room);
    }

    @Override
    public void handleClose(InventoryCloseEvent e) {
        // Return unsaved items from editable slots (0..44) when the player cancels/closes with ESC
        if (!(e.getPlayer() instanceof Player)) {
            return;
        }
        Player p = (Player) e.getPlayer();
        Inventory inv = e.getInventory();
        for (int i = 0; i < 45; i++) {
            ItemStack item = inv.getItem(i);
            if (item == null || item.getType() == Material.AIR) continue;
            HashMap<Integer, ItemStack> overflow = p.getInventory().addItem(item);
            for (ItemStack leftover : overflow.values()) {
                if (leftover == null || leftover.getType() == Material.AIR) continue;
                p.getWorld().dropItemNaturally(p.getLocation(), leftover);
            }
            inv.setItem(i, null);
        }
    }
}