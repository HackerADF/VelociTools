package dev.adf.VelociTools.velocity;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import dev.adf.VelociTools.common.messages.Messages;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class StaffChatToggleCommand implements SimpleCommand {

    private final StaffChatCommand staffChatCommand;
    private final VelociToolsVelocity plugin;

    public StaffChatToggleCommand(StaffChatCommand staffChatCommand, VelociToolsVelocity plugin) {
        this.staffChatCommand = staffChatCommand;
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

        // Toggle staff chat mode
        if (staffChatCommand.isToggled(player.getUniqueId())) {
            staffChatCommand.removeToggled(player.getUniqueId());
            player.sendMessage(legacy.deserialize(msgs.get("staffchat.toggle_off")));
        } else {
            staffChatCommand.addToggled(player.getUniqueId());
            player.sendMessage(legacy.deserialize(msgs.get("staffchat.toggle_on")));
        }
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
