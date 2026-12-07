# Modrinth Changelog

```markdown
🚀 X-Rooms v1.5 - Changelog

## ✨ New Features
- **Winner Rewards Delivery**: Winners now automatically receive configured room rewards after their inventory is restored (overflow items drop safely at their location).
- **Paginated Rooms GUI**: Added multi-page support (28 rooms per page) with Previous and Next Page navigation buttons in `/xrooms gui`.
- **Expanded Room Edit Menu**: Added in-GUI buttons for Min Players, Max Players, PVP Duration (via chat prompt), Schematic Reset toggle, and Room Permissions (custom permission + `require-permission` toggle).
- **New Commands & Permissions**: Added `/xrooms edit <room> require-permission <true/false>`, `/xrooms edit <room> permission <perm|none>`, `/xrooms edit <room> hologram toggle`, and the `xrooms.admin.debug` permission node.
- **Full Language Auto-Extraction & Sync**: Automatically extracts any bundled language configured in `config.yml` (`en`, `es`, `fr`, `ja`, `pt`, `ru`, `custom`) and brings all 7 language files to 100% key parity.

## ⚡ Improvements
- **Safe Reload & Shutdown**: `/xrooms reload` and server shutdown now cleanly restore active players' inventories and effects, cancel scheduled tasks, reset rooms, and re-detect hologram providers.
- **Hologram Improvements**: Respects `holograms.provider` (`AUTO`, `DecentHolograms`, `HolographicDisplays`, `NONE`), displays live `{time}` match countdowns, and updates HolographicDisplays lines in place instead of recreating holograms every 5 seconds.
- **Barrier Feedback & Anti-Spam**: Displays temporary client-side `room-settings.barrier-material` blocks when entry/escape is denied, with a 1.5s cooldown on denial messages.
- **Config & File Cleanup**: Preserves custom keys during file updates, preserves YAML comments in `config.yml` when updating `code:` or toggling `debug`, and deletes `.schem` files when a room is removed.
- **PlaceholderAPI Live Timer**: `%xroom_time_<room>%` now shows the live remaining time during matches, and `getVersion()` dynamically reads the plugin version.

## 🐛 Error Fixes
- **No-PvP Outside Active Matches**: Cancelled player damage inside rooms during `WAITING`, `STARTING`, and `ENDING` states.
- **Full Inventory Backup (Armor & Offhand)**: Fixed inventory saving/restoring to include storage, armor, and offhand items, recover orphaned backups on rejoin after crashes, and clear kits on combat-log when `restore-on-quit: false`.
- **Kit Cloning & Auto-Equip**: Cloned kit `ItemStack`s per player to prevent shared item mutations and auto-equipped armor pieces into empty armor slots.
- **WorldEdit & Folia Thread Safety**: Fixed asynchronous chunk access errors on standard WorldEdit (async execution is now restricted to FAWE while standard WorldEdit uses `SchedulerUtil.runRegion`), awaited schematic paste completion before resetting rooms to `WAITING`, and added `FastAsyncWorldEdit` selection detection.
- **Region Bounds & Null Guards**: Fixed positive-coordinate block boundary checks in `Room.isInside()`, guarded null move/teleport destinations and unloaded worlds, prevented post-win re-entry title spam when `winner-location` is unset, and initialized `DependencyManager` before `ConfigManager` so Adventure loads cleanly on Spigot.
- **Permissions, Validation & Sounds**: Fixed admin update notifications (`hasAdmin`), explicit `xrooms.player.*` checks, multi-word names in `/xrooms edit <room> rename`, ability limit clamping in commands, `min-players`/`max-players` validation (`>= 2`), and modern `Registry.SOUNDS` resolution.
- **Message Cleanup**: Removed duplicate `pvp-ended` keys and fixed translation typos in `fr.yml` and `ja.yml`.
```

---

# SpigotMC Changelog (BBCode)

```bbcode
[CENTER][B][SIZE=6][COLOR=#00BFFF]X-Rooms v1.5 - CHANGELOG[/COLOR][/SIZE][/B][/CENTER]

[SIZE=4][B][COLOR=#2ecc71]✨ New Features[/COLOR][/B][/SIZE]
[LIST]
[*]✨ [B]Winner Rewards Delivery:[/B] Winners now automatically receive configured room rewards after their inventory is restored (overflow drops safely).
[*]✨ [B]Paginated Rooms GUI:[/B] Added multi-page navigation (28 rooms per page) with Previous and Next Page buttons in [ICODE]/xrooms gui[/ICODE].
[*]✨ [B]Expanded Room Edit Menu:[/B] Added GUI controls for Min/Max Players, PVP Duration (chat prompt), Schematic Reset toggle, and Room Permissions (custom permission + [ICODE]require-permission[/ICODE] toggle).
[*]✨ [B]New Commands & Permissions:[/B] Added [ICODE]/xrooms edit <room> require-permission[/ICODE], [ICODE]permission[/ICODE], [ICODE]hologram toggle[/ICODE], and [ICODE]xrooms.admin.debug[/ICODE].
[*]✨ [B]Multi-Language Auto-Extraction:[/B] Automatically extracts any bundled language configured in [ICODE]config.yml[/ICODE] ([ICODE]en[/ICODE], [ICODE]es[/ICODE], [ICODE]fr[/ICODE], [ICODE]ja[/ICODE], [ICODE]pt[/ICODE], [ICODE]ru[/ICODE], [ICODE]custom[/ICODE]) with full key parity across all 7 files.
[/LIST]

[SIZE=4][B][COLOR=#f39c12]⚡ Improvements[/COLOR][/B][/SIZE]
[LIST]
[*]⚡ [B]Safe Reload & Shutdown:[/B] [ICODE]/xrooms reload[/ICODE] and plugin disable now restore active players' inventories/effects, cancel tasks, reset rooms, and re-detect hologram providers.
[*]⚡ [B]Hologram Enhancements:[/B] Enforces [ICODE]holograms.provider[/ICODE] ([ICODE]AUTO[/ICODE]/[ICODE]DH[/ICODE]/[ICODE]HD[/ICODE]/[ICODE]NONE[/ICODE]), displays live [ICODE]{time}[/ICODE] countdowns, and updates HolographicDisplays lines in place without recreating holograms.
[*]⚡ [B]Barrier Feedback & Anti-Spam:[/B] Shows temporary client-side [ICODE]barrier-material[/ICODE] blocks when movement is blocked, with a 1.5s cooldown on denial messages.
[*]⚡ [B]Config & File Cleanup:[/B] Preserves comments in [ICODE]config.yml[/ICODE] when updating [ICODE]code:[/ICODE] or toggling [ICODE]debug[/ICODE], preserves custom keys in [ICODE]ConfigUpdater[/ICODE], and deletes [ICODE].schem[/ICODE] files when a room is deleted.
[*]⚡ [B]Live PAPI Timer:[/B] [ICODE]%xroom_time_<room>%[/ICODE] now updates live during active matches and [ICODE]getVersion()[/ICODE] reads the plugin version dynamically.
[/LIST]

[SIZE=4][B][COLOR=#e74c3c]⚙️ Bug Fixes[/COLOR][/B][/SIZE]
[LIST]
[*]⚙️ [B]Pre-Fight Damage Protection:[/B] Cancelled PvP and player damage inside rooms while in [ICODE]WAITING[/ICODE], [ICODE]STARTING[/ICODE], or [ICODE]ENDING[/ICODE] states.
[*]⚙️ [B]Complete Inventory Backup:[/B] Now saves and restores storage, armor, and offhand slots, recovers orphaned backups on rejoin after crashes, and clears kits on combat-log if [ICODE]restore-on-quit[/ICODE] is [ICODE]false[/ICODE].
[*]⚙️ [B]Kit Cloning & Auto-Equip:[/B] Clones kit items per player and automatically equips armor pieces into empty armor slots.
[*]⚙️ [B]WorldEdit & Folia Fixes:[/B] Prevented async chunk access errors on standard WorldEdit (async is used only with FAWE), awaited schematic paste completion before resetting rooms to [ICODE]WAITING[/ICODE], and added FAWE selection detection.
[*]⚙️ [B]Region Bounds & Edge Cases:[/B] Fixed positive-coordinate block boundary checks, guarded null destinations and unloaded worlds, prevented post-win entry title spam, and fixed Adventure load order on Spigot.
[*]⚙️ [B]Commands, Permissions & Sounds:[/B] Fixed update notifications ([ICODE]hasAdmin[/ICODE]), [ICODE]xrooms.player.*[/ICODE] checks, multi-word display names in [ICODE]rename[/ICODE], ability limit clamping, min/max player bounds ([ICODE]>= 2[/ICODE]), modern [ICODE]Registry.SOUNDS[/ICODE] support, duplicate message keys, and translation typos.
[/LIST]
```
