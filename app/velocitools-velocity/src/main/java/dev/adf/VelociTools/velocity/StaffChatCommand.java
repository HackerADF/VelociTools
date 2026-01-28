package dev.adf.VelociTools.velocity;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import dev.adf.VelociTools.common.config.StaffChatConfig;
import dev.adf.VelociTools.common.messages.Messages;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class StaffChatCommand implements SimpleCommand {

    private final VelociToolsVelocity plugin;
    private final Set<UUID> toggled = ConcurrentHashMap.newKeySet();

    public StaffChatCommand(VelociToolsVelocity plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(Invocation invocation) {
        if (!(invocation.source() instanceof Player player)) {
            invocation.source().sendMessage(
                    LegacyComponentSerializer.legacyAmpersand()
                            .deserialize("&cOnly players can use this command."));
            return;
        }

        Messages msgs = plugin.getMessages();
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacyAmpersand();
        String[] args = invocation.arguments();

        if (args.length == 0) {
            // Toggle mode
            if (toggled.remove(player.getUniqueId())) {
                player.sendMessage(legacy.deserialize(msgs.get("staffchat.toggle_off")));
            } else {
                toggled.add(player.getUniqueId());
                player.sendMessage(legacy.deserialize(msgs.get("staffchat.toggle_on")));
            }
            return;
        }

        String message = String.join(" ", args);
        plugin.sendStaffChat(player, message);
    }

    boolean isToggled(UUID uuid) {
        return toggled.contains(uuid);
    }

    void addToggled(UUID uuid) {
        toggled.add(uuid);
    }

    void removeToggled(UUID uuid) {
        toggled.remove(uuid);
    }

    @Override
    public CompletableFuture<List<String>> suggestAsync(Invocation invocation) {
        return CompletableFuture.completedFuture(Collections.emptyList());
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission("velocitools.staffchat");
    }
}
