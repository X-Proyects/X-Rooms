package com.fabian.xrooms.commands;

import com.fabian.xrooms.XRooms;
import com.fabian.xrooms.managers.ConfigManager;
import com.fabian.xrooms.menus.RoomsMenu;
import com.fabian.xrooms.models.Room;
import com.fabian.xapi.colors.TextUtil;
import com.fabian.xapi.scheduler.SchedulerUtil;
import com.fabian.xrooms.utils.WorldEditUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import java.util.ArrayList;
import org.bukkit.entity.Player;
import java.util.List;
import org.bukkit.Location;
import java.util.stream.Collectors;

public class CommandManager implements CommandExecutor, TabCompleter {

    private final XRooms plugin;

    public CommandManager(XRooms plugin) {
        this.plugin = plugin;
        plugin.getCommand("xrooms").setExecutor(this);
        plugin.getCommand("xrooms").setTabCompleter(this);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            completions.add("gui");
            completions.add("create");
            completions.add("delete");
            completions.add("reload");
            completions.add("help");
            completions.add("redefine");
            completions.add("edit");
            completions.add("tp");
            completions.add("saveschematic");
            completions.add("debug");
            completions.add("forcemessages");
            return completions.stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase()))
                    .collect(Collectors.toList());
        }
        
        if (args.length == 2 && (args[0].equalsIgnoreCase("edit") || args[0].equalsIgnoreCase("delete") || args[0].equalsIgnoreCase("redefine") || args[0].equalsIgnoreCase("tp") || args[0].equalsIgnoreCase("saveschematic"))) {
            return plugin.getRoomManager().getAllRooms().stream()
                    .map(Room::getName)
                    .filter(s -> s.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("edit")) {
            completions.add("rename");
            completions.add("pvp-duration");
            completions.add("min-players");
            completions.add("max-players");
            completions.add("entry-sound");
            completions.add("kill-sound");
            completions.add("hologram");
            completions.add("abilities");
            completions.add("view-equipment");
            completions.add("winner-location");
            completions.add("schematic-reset");
            completions.add("require-permission");
            completions.add("permission");
            completions.add("title");
            completions.add("subtitle");
            return completions.stream()
                    .filter(s -> s.startsWith(args[2].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 4 && args[0].equalsIgnoreCase("edit")) {
            if (args[2].equalsIgnoreCase("abilities") || args[2].equalsIgnoreCase("ability")) {
                completions.add("strength");
                completions.add("speed");
                completions.add("resistance");
                completions.add("haste");
                completions.add("regeneration");
                completions.add("fire_resistance");
                completions.add("jump");
                completions.add("saturation");
                completions.add("absorption");
                completions.add("fly");
                return completions.stream()
                        .filter(s -> s.startsWith(args[3].toLowerCase()))
                        .collect(Collectors.toList());
            } else if (args[2].equalsIgnoreCase("hologram")) {
                completions.add("movehere");
                completions.add("move");
                completions.add("line");
                completions.add("toggle");
                return completions.stream()
                        .filter(s -> s.startsWith(args[3].toLowerCase()))
                        .collect(Collectors.toList());
            } else if (args[2].equalsIgnoreCase("entry-sound") || args[2].equalsIgnoreCase("kill-sound")) {
                List<String> soundNames = new ArrayList<>();
                try {
                    org.bukkit.Registry<org.bukkit.Sound> registry = org.bukkit.Registry.SOUNDS;
                    for (org.bukkit.Sound sound : registry) {
                        soundNames.add(sound.getKey().getKey().toUpperCase().replace(".", "_"));
                    }
                } catch (Exception | NoSuchFieldError ex) {
                    try {
                        for (Object s : org.bukkit.Sound.class.getEnumConstants()) {
                            soundNames.add(((Enum<?>) s).name());
                        }
                    } catch (Exception ignored) {}
                }
                String prefix = args[3].toUpperCase();
                return soundNames.stream()
                        .filter(s -> s.startsWith(prefix))
                        .sorted()
                        .collect(Collectors.toList());
            } else if (args[2].equalsIgnoreCase("schematic-reset") || args[2].equalsIgnoreCase("require-permission")) {
                completions.add("true");
                completions.add("false");
                return completions.stream()
                        .filter(s -> s.startsWith(args[3].toLowerCase()))
                        .collect(Collectors.toList());
            }
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("forcemessages")) {
            completions.add("new");
            completions.add("keep");
            return completions.stream()
                    .filter(s -> s.startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("forcemessages")) {
            completions.add("all");
            java.util.List<String> langs = plugin.getConfigManager().getAvailableLanguages();
            completions.addAll(langs);
            return completions.stream()
                    .filter(s -> s.startsWith(args[2].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 5 && args[0].equalsIgnoreCase("edit") && args[2].equalsIgnoreCase("hologram") && args[3].equalsIgnoreCase("line")) {
            completions.add("add");
            completions.add("edit");
            return completions.stream()
                    .filter(s -> s.startsWith(args[4].toLowerCase()))
                    .collect(Collectors.toList());
        }

        return new ArrayList<>();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        plugin.getDebugLogger().debug("CommandManager", "Command executed by " + sender.getName() + ": /xrooms " + String.join(" ", args));
        if (args.length == 0) {
            if (sender instanceof Player) {
                sendHelp((Player) sender);
            } else {
                sendConsoleHelp(sender);
            }
            return true;
        }

        String sub = args[0].toLowerCase();

        // Console-allowed commands
        if (sub.equals("reload")) {
            if (!sender.hasPermission("xrooms.admin.reload")) {
                TextUtil.send(sender, plugin.getConfigManager().getMessage("no-permission"));
                return true;
            }
            plugin.getDebugLogger().debug("CommandManager", "Reload command executed");
            if (plugin.getRoomListener() != null) {
                plugin.getRoomListener().shutdown();
            }
            if (plugin.getHologramManager() != null) {
                plugin.getHologramManager().cleanup();
            }
            plugin.getConfigManager().reload();
            plugin.getRoomManager().loadAll();
            if (plugin.getHologramManager() != null) {
                plugin.getHologramManager().detectProvider();
            }
            if (plugin.getRoomListener() != null) {
                plugin.getRoomListener().reload();
            }
            plugin.startSchematicTask();
            TextUtil.send(sender, plugin.getConfigManager().getMessage("plugin-reloaded"));
            return true;
        }

        if (sub.equals("help")) {
            if (sender instanceof Player) {
                sendHelp((Player) sender);
            } else {
                sendConsoleHelp(sender);
            }
            return true;
        }

        if (sub.equals("debug")) {
            if (sender instanceof Player) {
                Player player = (Player) sender;
                if (!plugin.getPermissionManager().canDebug(player)) {
                    player.sendMessage(plugin.getConfigManager().getMessage("no-permission"));
                    return true;
                }
                java.util.UUID debugPlayer = plugin.getDebugLogger().getDebugPlayer();
                if (debugPlayer != null && debugPlayer.equals(player.getUniqueId())) {
                    plugin.getDebugLogger().setDebugPlayer(null);
                    TextUtil.sendMessage(player,
                            plugin.getConfigManager().getPrefix() + "&7Debug mode: &cdisabled");
                } else {
                    plugin.getDebugLogger().setDebugPlayer(player.getUniqueId());
                    TextUtil.sendMessage(player,
                            plugin.getConfigManager().getPrefix() + "&7Debug mode: &aenabled &7(messages sent to you)");
                }
            } else {
                boolean dbg = plugin.getConfigManager().getConfig().getBoolean("debug", false);
                plugin.getConfigManager().setDebugPreservingComments(!dbg);
                TextUtil.send(sender, TextUtil.translateColors(
                        plugin.getConfigManager().getPrefix() + "&7Debug mode: " + (!dbg ? "&aenabled &7(console)" : "&cdisabled")));
            }
            return true;
        }

        if (sub.equals("forcemessages")) {
            if (!sender.hasPermission("xrooms.admin.forcemessages")) {
                TextUtil.send(sender, plugin.getConfigManager().getMessage("no-permission"));
                return true;
            }
            plugin.getDebugLogger().debug("CommandManager", "ForceMessages command executed");
            handleForceMessages(sender, args);
            return true;
        }

        // Player-only commands
        if (!(sender instanceof Player)) {
            sender.sendMessage(plugin.getConfigManager().getMessage("only-players"));
            return true;
        }

        Player player = (Player) sender;

        if (sub.equals("-gui") || sub.equals("gui")) {
            if (!plugin.getPermissionManager().canOpenGui(player)) {
                player.sendMessage(plugin.getConfigManager().getMessage("no-permission"));
                return true;
            }
            new RoomsMenu().open(player);
            return true;
        }

        if (sub.equals("create")) {
            if (!plugin.getPermissionManager().canCreate(player)) {
                player.sendMessage(plugin.getConfigManager().getMessage("no-permission"));
                return true;
            }
            if (args.length < 2) {
                player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-create")));
                return true;
            }

            WorldEditUtils.RegionSelection sel = WorldEditUtils.getSelection(player);
            if (sel == null) {
                player.sendMessage(plugin.getConfigManager().getMessage("no-selection"));
                return true;
            }

            String name = args[1];
            if (!com.fabian.xrooms.managers.RoomManager.isValidRoomName(name)) {
                TextUtil.send(sender, TextUtil.translateColors(
                        plugin.getConfigManager().getPrefix()
                                + "&cInvalid room name. Use only letters, numbers, "
                                + "underscores, and hyphens (1-32 chars)."));
                return true;
            }
            if (plugin.getRoomManager().getRoom(name) != null) {
                player.sendMessage(plugin.getConfigManager().getMessage("room-already-exists").replace("{name}", name));
                return true;
            }
            Room room = new Room(name);
            room.setWorldName(sel.world);
            room.setMinX(Math.min(sel.min.getX(), sel.max.getX()));
            room.setMinY(Math.min(sel.min.getY(), sel.max.getY()));
            room.setMinZ(Math.min(sel.min.getZ(), sel.max.getZ()));
            room.setMaxX(Math.max(sel.min.getX(), sel.max.getX()));
            room.setMaxY(Math.max(sel.min.getY(), sel.max.getY()));
            room.setMaxZ(Math.max(sel.min.getZ(), sel.max.getZ()));

            plugin.getRoomManager().createRoom(room);
            plugin.getDebugLogger().debug("CommandManager", "Room created: " + name);
            player.sendMessage(plugin.getConfigManager().getMessage("room-created").replace("{name}", name));
            return true;
        }

        if (sub.equals("delete")) {
            if (!plugin.getPermissionManager().canDelete(player)) {
                player.sendMessage(plugin.getConfigManager().getMessage("no-permission"));
                return true;
            }
            if (args.length < 2) {
                player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-delete")));
                return true;
            }

            String name = args[1];
            if (!com.fabian.xrooms.managers.RoomManager.isValidRoomName(name)) {
                TextUtil.send(sender, TextUtil.translateColors(
                        plugin.getConfigManager().getPrefix()
                                + "&cInvalid room name. Use only letters, numbers, "
                                + "underscores, and hyphens (1-32 chars)."));
                return true;
            }
            if (plugin.getRoomManager().getRoom(name) == null) {
                player.sendMessage(plugin.getConfigManager().getMessage("room-not-found"));
                return true;
            }

            plugin.getRoomManager().deleteRoom(name);
            player.sendMessage(plugin.getConfigManager().getMessage("room-deleted").replace("{name}", name));
            return true;
        }

        if (sub.equals("redefine")) {
            if (!plugin.getPermissionManager().canEdit(player)) {
                player.sendMessage(plugin.getConfigManager().getMessage("no-permission"));
                return true;
            }
            if (args.length < 2) {
                player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-redefine")));
                return true;
            }

            Room room = plugin.getRoomManager().getRoom(args[1]);
            if (room == null) {
                player.sendMessage(plugin.getConfigManager().getMessage("room-not-found"));
                return true;
            }

            WorldEditUtils.RegionSelection sel = WorldEditUtils.getSelection(player);
            if (sel == null) {
                player.sendMessage(plugin.getConfigManager().getMessage("no-selection"));
                return true;
            }

            room.setWorldName(sel.world);
            room.setMinX(Math.min(sel.min.getX(), sel.max.getX()));
            room.setMinY(Math.min(sel.min.getY(), sel.max.getY()));
            room.setMinZ(Math.min(sel.min.getZ(), sel.max.getZ()));
            room.setMaxX(Math.max(sel.min.getX(), sel.max.getX()));
            room.setMaxY(Math.max(sel.min.getY(), sel.max.getY()));
            room.setMaxZ(Math.max(sel.min.getZ(), sel.max.getZ()));

            plugin.getRoomManager().saveRoom(room);
            player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", room.getName()));
            return true;
        }

        if (sub.equals("tp")) {
            if (!plugin.getPermissionManager().canTp(player)) {
                player.sendMessage(plugin.getConfigManager().getMessage("no-permission"));
                return true;
            }
            if (args.length < 2) {
                player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-tp")));
                return true;
            }
            Room room = plugin.getRoomManager().getRoom(args[1]);
            if (room == null) {
                player.sendMessage(plugin.getConfigManager().getMessage("room-not-found"));
                return true;
            }
            org.bukkit.World world = org.bukkit.Bukkit.getWorld(room.getWorldName());
            if (world == null) {
                player.sendMessage(plugin.getConfigManager().getMessage("room-not-found"));
                return true;
            }
            double cx = (room.getMinX() + room.getMaxX()) / 2.0;
            double cy = room.getMinY() + 1.0;
            double cz = (room.getMinZ() + room.getMaxZ()) / 2.0;
            Location loc = new Location(world, cx, cy, cz);
            SchedulerUtil.teleport(player, loc);
            player.sendMessage(plugin.getConfigManager().getMessage("teleported").replace("{name}", room.getDisplayName()));
            return true;
        }

        if (sub.equals("saveschematic")) {
            if (!plugin.getPermissionManager().canEdit(player)) {
                player.sendMessage(plugin.getConfigManager().getMessage("no-permission"));
                return true;
            }
            if (args.length < 2) {
                player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-saveschematic")));
                return true;
            }
            Room room = plugin.getRoomManager().getRoom(args[1]);
            if (room == null) {
                player.sendMessage(plugin.getConfigManager().getMessage("room-not-found"));
                return true;
            }

            player.sendMessage(plugin.getConfigManager().getMessage("saving-schematic"));
            WorldEditUtils.saveSchematic(plugin, room, player, success -> {
                if (success) {
                    room.setSchematicEnabled(true);
                    plugin.getRoomManager().saveRoom(room);
                    player.sendMessage(plugin.getConfigManager().getMessage("schematic-saved"));
                } else {
                    player.sendMessage(plugin.getConfigManager().getMessage("schematic-error"));
                }
            });
            return true;
        }

        if (sub.equals("edit")) {
            if (!plugin.getPermissionManager().canEdit(player)) {
                player.sendMessage(plugin.getConfigManager().getMessage("no-permission"));
                return true;
            }
            if (args.length < 3) {
                player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-edit")));
                return true;
            }

            String roomName = args[1];
            Room room = plugin.getRoomManager().getRoom(roomName);
            if (room == null) {
                player.sendMessage(plugin.getConfigManager().getMessage("room-not-found"));
                return true;
            }

            String action = args[2].toLowerCase();
            switch (action) {
                case "rename":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-edit-rename").replace("{room}", roomName)));
                        return true;
                    }
                    StringBuilder renameBuilder = new StringBuilder();
                    for (int i = 3; i < args.length; i++) renameBuilder.append(args[i]).append(" ");
                    room.setDisplayName(renameBuilder.toString().trim());
                    plugin.getRoomManager().saveRoom(room);
                    player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    break;
                case "pvp-duration":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-edit-pvp-duration").replace("{room}", roomName)));
                        return true;
                    }
                    try {
                        int dur = Integer.parseInt(args[3]);
                        room.setPvpDuration(dur < 0 ? -1 : dur);
                        plugin.getRoomManager().saveRoom(room);
                        player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    } catch (NumberFormatException e) {
                        player.sendMessage(plugin.getConfigManager().getMessage("invalid-number"));
                    }
                    break;
                case "min-players":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-edit-min-players").replace("{room}", roomName)));
                        return true;
                    }
                    try {
                        int num = Math.max(2, Integer.parseInt(args[3]));
                        room.setMinPlayers(num);
                        if (room.getMaxPlayers() < num) {
                            room.setMaxPlayers(num);
                        }
                        plugin.getRoomManager().saveRoom(room);
                        player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    } catch (NumberFormatException e) {
                        player.sendMessage(plugin.getConfigManager().getMessage("invalid-number"));
                    }
                    break;
                case "max-players":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-edit-max-players").replace("{room}", roomName)));
                        return true;
                    }
                    try {
                        int num = Integer.parseInt(args[3]);
                        int minAllowed = Math.max(2, room.getMinPlayers());
                        if (num < minAllowed) {
                            num = minAllowed;
                        }
                        room.setMaxPlayers(num);
                        plugin.getRoomManager().saveRoom(room);
                        player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    } catch (NumberFormatException e) {
                        player.sendMessage(plugin.getConfigManager().getMessage("invalid-number"));
                    }
                    break;
                case "require-permission":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", "/xrooms edit " + roomName + " require-permission <true/false>"));
                        return true;
                    }
                    room.setRequirePermission(Boolean.parseBoolean(args[3]));
                    plugin.getRoomManager().saveRoom(room);
                    player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    break;
                case "permission":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", "/xrooms edit " + roomName + " permission <permission|none>"));
                        return true;
                    }
                    String permArg = args[3];
                    room.setPermission(permArg.equalsIgnoreCase("none") ? "" : permArg);
                    plugin.getRoomManager().saveRoom(room);
                    player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    break;
                case "entry-sound":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-edit-entry-sound").replace("{room}", roomName)));
                        return true;
                    }
                    player.sendMessage(plugin.getConfigManager().getMessage("sound-info-entry"));
                    room.setEntrySound(args[3].toUpperCase());
                    plugin.getRoomManager().saveRoom(room);
                    player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    break;
                case "kill-sound":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-edit-kill-sound").replace("{room}", roomName)));
                        return true;
                    }
                    player.sendMessage(plugin.getConfigManager().getMessage("sound-info-kill"));
                    room.setKillSound(args[3].toUpperCase());
                    plugin.getRoomManager().saveRoom(room);
                    player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    break;
                case "title":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-edit-title").replace("{room}", roomName)));
                        return true;
                    }
                    StringBuilder titleBuilder = new StringBuilder();
                    for (int i = 3; i < args.length; i++) titleBuilder.append(args[i]).append(" ");
                    room.setEntryTitle(titleBuilder.toString().trim());
                    plugin.getRoomManager().saveRoom(room);
                    player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    break;
                case "subtitle":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-edit-subtitle").replace("{room}", roomName)));
                        return true;
                    }
                    StringBuilder subBuilder = new StringBuilder();
                    for (int i = 3; i < args.length; i++) subBuilder.append(args[i]).append(" ");
                    room.setEntrySubtitle(subBuilder.toString().trim());
                    plugin.getRoomManager().saveRoom(room);
                    player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    break;
                case "hologram":
                    if (!org.bukkit.Bukkit.getPluginManager().isPluginEnabled("DecentHolograms") && !org.bukkit.Bukkit.getPluginManager().isPluginEnabled("HolographicDisplays")) {
                        player.sendMessage(plugin.getConfigManager().getMessage("no-hologram-plugin"));
                        return true;
                    }
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", "/xrooms edit " + roomName + " hologram <movehere/move/line/toggle>"));
                        return true;
                    }
                    String holoAction = args[3].toLowerCase();
                    switch (holoAction) {
                        case "toggle":
                            room.setHologramEnabled(!room.isHologramEnabled());
                            plugin.getRoomManager().saveRoom(room);
                            if (plugin.getHologramManager() != null) {
                                plugin.getHologramManager().updateHolograms();
                            }
                            player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                            break;
                        case "movehere":
                            room.setHologramLocation(player.getLocation());
                            plugin.getRoomManager().saveRoom(room);
                            player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                            break;
                        case "move":
                            if (args.length < 7) {
                                player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", "/xrooms edit " + roomName + " hologram move <x> <y> <z>"));
                                return true;
                            }
                            try {
                                double x = Double.parseDouble(args[4]);
                                double y = Double.parseDouble(args[5]);
                                double z = Double.parseDouble(args[6]);
                                room.setHologramLocation(new Location(player.getWorld(), x, y, z));
                                plugin.getRoomManager().saveRoom(room);
                                player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                            } catch (NumberFormatException e) {
                                player.sendMessage(plugin.getConfigManager().getMessage("invalid-coordinates"));
                            }
                            break;
                        case "line":
                            if (args.length < 6) {
                                player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", "/xrooms edit " + roomName + " hologram line <edit/add> ..."));
                                return true;
                            }
                            String lineAction = args[4].toLowerCase();
                            if (lineAction.equals("add")) {
                                StringBuilder sb = new StringBuilder();
                                for (int i = 5; i < args.length; i++) sb.append(args[i]).append(" ");
                                room.getHologramLines().add(sb.toString().trim());
                                plugin.getRoomManager().saveRoom(room);
                                player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                            } else if (lineAction.equals("edit")) {
                                if (args.length < 7) {
                                    player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", "/xrooms edit " + roomName + " hologram line edit <line> <text>"));
                                    return true;
                                }
                                try {
                                    int index = Integer.parseInt(args[5]) - 1;
                                    if (index < 0 || index >= room.getHologramLines().size()) {
                                        player.sendMessage(plugin.getConfigManager().getMessage("invalid-line"));
                                        return true;
                                    }
                                    StringBuilder sb = new StringBuilder();
                                    for (int i = 6; i < args.length; i++) sb.append(args[i]).append(" ");
                                    room.getHologramLines().set(index, sb.toString().trim());
                                    plugin.getRoomManager().saveRoom(room);
                                    player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                                } catch (NumberFormatException e) {
                                    player.sendMessage(plugin.getConfigManager().getMessage("invalid-line-number"));
                                }
                            }
                            break;
                    }
                    break;
                case "winner-location":
                    room.setWinnerLocation(player.getLocation());
                    plugin.getRoomManager().saveRoom(room);
                    player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    break;
                case "view-equipment":
                    new com.fabian.xrooms.menus.EquipmentViewMenu(room, true).open(player);
                    break;
                case "abilities":
                case "ability":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-edit-abilities").replace("{room}", roomName)));
                        player.sendMessage(plugin.getConfigManager().getMessage("abilities-info"));
                        return true;
                    }
                    String ability = args[3].toLowerCase();
                    int level = 1;
                    if (args.length >= 5) {
                        try {
                            level = Math.max(0, Integer.parseInt(args[4]));
                        } catch (NumberFormatException e) {
                            player.sendMessage(plugin.getConfigManager().getMessage("invalid-number"));
                            return true;
                        }
                    }

                    int limit = plugin.getConfigManager().getAbilitiesLimits().getOrDefault(ability, 5);
                    if (level > limit) {
                        level = limit;
                    }

                    int current = room.getAbilities().getOrDefault(ability, 0);
                    if (current > 0 && args.length < 5) {
                        room.getAbilities().put(ability, 0);
                    } else {
                        room.getAbilities().put(ability, level);
                    }

                    plugin.getRoomManager().saveRoom(room);
                    int newLevel = room.getAbilities().getOrDefault(ability, 0);
                    String status = newLevel > 0 ?
                            plugin.getConfigManager().getMessageRaw("gui-ability-status-on").replace("{level}", String.valueOf(newLevel)) :
                            plugin.getConfigManager().getMessageRaw("gui-ability-status-off");

                    plugin.getConfigManager().sendMessageRaw(player,
                        plugin.getConfigManager().getMessageRaw("room-edited").replace("{room}", roomName)
                        + " &7(" + status + "&7)"
                    );
                    break;
                case "reward":
                case "equipment":
                    new com.fabian.xrooms.menus.RoomEditMenu(room).open(player);
                    break;
                case "schematic-reset":
                    if (args.length < 4) {
                        player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", "/xrooms edit " + roomName + " schematic-reset <true/false>"));
                        return true;
                    }
                    boolean enable = Boolean.parseBoolean(args[3]);
                    room.setSchematicEnabled(enable);
                    plugin.getRoomManager().saveRoom(room);
                    player.sendMessage(plugin.getConfigManager().getMessage("room-edited").replace("{room}", roomName));
                    break;
                default:
                    player.sendMessage(plugin.getConfigManager().getMessage("usage").replace("{usage}", plugin.getConfigManager().getMessageRaw("usage-edit")));
                    break;
            }
            return true;
        }

        return true;
    }

    private void sendHelp(Player player) {
        ConfigManager cm = plugin.getConfigManager();
        player.sendMessage(cm.getMessage("help-header"));
        player.sendMessage(cm.color("&f" + cm.getMessage("help-gui")));
        player.sendMessage(cm.color("&f" + cm.getMessage("help-create")));
        player.sendMessage(cm.color("&f" + cm.getMessage("help-delete")));
        player.sendMessage(cm.color("&f" + cm.getMessage("help-redefine")));
        player.sendMessage(cm.color("&f" + cm.getMessage("help-tp")));
        player.sendMessage(cm.color("&f" + cm.getMessage("help-saveschematic")));
        player.sendMessage(cm.color("&f" + cm.getMessage("help-edit")));
        player.sendMessage(cm.color("&f" + cm.getMessage("help-edit-options")));
        player.sendMessage(cm.color("&f" + cm.getMessage("help-reload")));
        player.sendMessage(cm.getMessage("help-footer"));
    }

    private void sendConsoleHelp(CommandSender sender) {
        ConfigManager cm = plugin.getConfigManager();
        TextUtil.send(sender, cm.getMessage("help-header"));
        TextUtil.send(sender, cm.color("&f" + cm.getMessage("help-reload")));
        TextUtil.send(sender, cm.color("&f" + cm.getMessage("help-console-only")));
        TextUtil.send(sender, cm.getMessage("help-footer"));
    }

    /**
     * Handles the /xr forcemessages <new|keep> <all|language> subcommand.
     */
    private void handleForceMessages(CommandSender sender, String[] args) {
        ConfigManager cm = plugin.getConfigManager();
        String currentLang = cm.getConfig().getString("language", "en");

        if (args.length < 2) {
            // No mode specified — show current language + usage
            TextUtil.send(sender, cm.getMessage("force-messages-current").replace("{0}", currentLang));
            TextUtil.send(sender, cm.getMessage("force-messages-usage"));
            return;
        }

        String mode = args[1].toLowerCase(); // new or keep

        if (!mode.equals("new") && !mode.equals("keep")) {
            TextUtil.send(sender, cm.getMessage("force-messages-invalid-mode"));
            TextUtil.send(sender, cm.getMessage("force-messages-usage"));
            return;
        }

        if (args.length < 3) {
            TextUtil.send(sender, cm.getMessage("force-messages-usage"));
            return;
        }

        String target = args[2].toLowerCase(); // all or specific language

        if (target.equals("all")) {
            // Apply to ALL languages on disk
            java.util.List<String> langs = cm.getAvailableLanguages();
            if (langs.isEmpty()) {
                TextUtil.send(sender, cm.getMessage("language-not-found").replace("{0}", "none"));
                return;
            }
            int count = 0;
            for (String lang : langs) {
                boolean success;
                if (mode.equals("new")) {
                    success = cm.forceNewMessageFile(lang);
                } else {
                    success = cm.forceKeepMessageFile(lang);
                }
                if (success) count++;
            }
            // Reload messages since the active language may have changed
            cm.reload();
            if (mode.equals("new")) {
                TextUtil.send(sender, cm.getMessage("force-messages-reset-all").replace("{0}", String.valueOf(count)));
            } else {
                TextUtil.send(sender, cm.getMessage("force-messages-all").replace("{0}", String.valueOf(count)));
            }
        } else {
            // Apply to a specific language
            String lang = target;
            // Verify the language file exists (either on disk or in JAR)
            java.util.List<String> available = cm.getAvailableLanguages();
            boolean existsOnDisk = available.contains(lang);
            boolean existsInJar = plugin.getResource("messages/" + lang + ".yml") != null;

            if (!existsOnDisk && !existsInJar) {
                TextUtil.send(sender, cm.getMessage("language-not-found").replace("{0}", String.join(", ", available)));
                return;
            }

            boolean success;
            if (mode.equals("new")) {
                success = cm.forceNewMessageFile(lang);
            } else {
                success = cm.forceKeepMessageFile(lang);
            }

            if (!success) {
                TextUtil.send(sender, cm.getMessage("language-not-found").replace("{0}", String.join(", ", available)));
                return;
            }

            boolean isActiveLang = lang.equalsIgnoreCase(currentLang);

            // Reload if the updated file is the active language
            if (isActiveLang) {
                cm.reload();
            }

            if (mode.equals("new")) {
                if (isActiveLang) {
                    TextUtil.send(sender, cm.getMessage("force-messages-reset-success").replace("{0}", lang));
                } else {
                    TextUtil.send(sender, cm.getMessage("force-messages-reset-no-active").replace("{0}", lang));
                }
            } else {
                if (isActiveLang) {
                    TextUtil.send(sender, cm.getMessage("force-messages-success").replace("{0}", lang));
                } else {
                    TextUtil.send(sender, cm.getMessage("force-messages-no-changes").replace("{0}", lang));
                }
            }
        }
    }
}
