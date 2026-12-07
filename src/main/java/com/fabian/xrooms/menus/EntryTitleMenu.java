package com.fabian.xrooms.menus;

import com.fabian.xapi.menu.Menu;
import com.fabian.xrooms.XRooms;
import com.fabian.xrooms.models.Room;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Arrays;
import java.util.List;

public class EntryTitleMenu extends Menu {

    private final XRooms xrooms;
    private final Room room;

    public EntryTitleMenu(Room room) {
        super(XRooms.getInstance());
        this.xrooms = XRooms.getInstance();
        this.room = room;
    }

    @Override
    public String getTitle() {
        return xrooms.getConfigManager().getMessageRaw("gui-entry-title-menu-title").replace("{name}", room.getDisplayName());
    }

    @Override
    public int getSize() {
        return 27;
    }

    @Override
    public void handleClick(InventoryClickEvent e) {
        if (e.getCurrentItem() == null) return;
        Player p = (Player) e.getWhoClicked();
        xrooms.getDebugLogger().debug("EntryTitleMenu", p.getName() + " clicked slot " + e.getSlot() + " for room " + room.getName());

        switch (e.getSlot()) {
            case 11: // Edit Title
                xrooms.getChatInputManager().requestInput(p, xrooms.getConfigManager().getMessageRaw("chat-entry-title-prompt"), input -> {
                    room.setEntryTitle(input);
                    xrooms.getRoomManager().saveRoom(room);
                    p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                    new EntryTitleMenu(room).open(p);
                }, () -> new EntryTitleMenu(room).open(p));
                break;
            case 13: // Edit Subtitle
                xrooms.getChatInputManager().requestInput(p, xrooms.getConfigManager().getMessageRaw("chat-entry-subtitle-prompt"), input -> {
                    room.setEntrySubtitle(input);
                    xrooms.getRoomManager().saveRoom(room);
                    p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                    new EntryTitleMenu(room).open(p);
                }, () -> new EntryTitleMenu(room).open(p));
                break;
            case 15: // Reset to defaults
                room.setEntryTitle("&b&l{name}");
                room.setEntrySubtitle("");
                xrooms.getRoomManager().saveRoom(room);
                p.sendMessage(xrooms.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
                new EntryTitleMenu(room).open(p);
                break;
            case 22: // Back
                new RoomEditMenu(room).open(p);
                break;
        }
    }

    @Override
    public void setMenuItems() {
        xrooms.getDebugLogger().debug("EntryTitleMenu", "Opening entry title menu for room " + room.getName());
        fillBorder(createItem(Material.LIGHT_BLUE_STAINED_GLASS_PANE, " ", (List<String>) null));

        inventory.setItem(11, createItem(Material.OAK_SIGN,
                xrooms.getConfigManager().getMessageRaw("gui-entry-title"),
                Arrays.asList(
                        xrooms.getConfigManager().getMessageRaw("gui-current-value").replace("{value}",
                                room.getEntryTitle().replace("{name}", room.getDisplayName())),
                        "",
                        xrooms.getConfigManager().getMessageRaw("gui-click-to-edit")
                )));

        inventory.setItem(13, createItem(Material.BIRCH_SIGN,
                xrooms.getConfigManager().getMessageRaw("gui-entry-subtitle"),
                Arrays.asList(
                        xrooms.getConfigManager().getMessageRaw("gui-current-value").replace("{value}",
                                room.getEntrySubtitle().isEmpty() ? "&7(None)" : room.getEntrySubtitle()),
                        "",
                        xrooms.getConfigManager().getMessageRaw("gui-click-to-edit")
                )));

        inventory.setItem(15, createItem(Material.BARRIER,
                xrooms.getConfigManager().getMessageRaw("gui-entry-reset"),
                Arrays.asList(xrooms.getConfigManager().getMessageRaw("gui-entry-reset-lore"))));

        inventory.setItem(22, createItem(Material.ARROW,
                xrooms.getConfigManager().getMessageRaw("gui-back"), (List<String>) null));
    }
}