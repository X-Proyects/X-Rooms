package com.fabian.xrooms.managers;

import com.fabian.xapi.XAPI;
import com.fabian.xrooms.XRooms;
import org.bukkit.entity.Player;

import java.util.function.Consumer;

/**
 * Thin X-Rooms adapter over {@link com.fabian.xapi.input.ChatInputManager}.
 * Closes the player's inventory, displays X-Rooms cancel instructions, and delegates
 * thread-safe (Folia-aware) chat capture and quit cleanup to X-API.
 */
public class ChatInputManager {

    private final XRooms plugin;
    private final com.fabian.xapi.input.ChatInputManager delegate;

    public ChatInputManager(XRooms plugin) {
        this.plugin = plugin;
        this.delegate = XAPI.createChatInputManager(plugin);
    }

    public void requestInput(Player player, String message, Consumer<String> callback) {
        requestInput(player, message, callback, null);
    }

    public void requestInput(Player player, String message, Consumer<String> callback, Runnable onCancel) {
        if (player == null || callback == null) return;
        plugin.getDebugLogger().debug("ChatInputManager", "Requesting input from " + player.getName());
        player.closeInventory();
        delegate.prompt(player, message, "cancel", input -> {
            plugin.getDebugLogger().debug("ChatInputManager", "Processing input from " + player.getName() + ": " + input);
            callback.accept(input);
        }, () -> {
            plugin.getDebugLogger().debug("ChatInputManager", "Input cancelled by " + player.getName());
            player.sendMessage(plugin.getConfigManager().getMessageRaw("chat-action-cancelled"));
            if (onCancel != null) {
                onCancel.run();
            }
        });
        player.sendMessage(plugin.getConfigManager().getMessageRaw("chat-cancel-info"));
    }

    public void clear(Player player) {
        delegate.cancel(player);
    }

    public void clearAll() {
        delegate.clearAll();
    }

    public void unregister() {
        delegate.unregister();
    }
}
