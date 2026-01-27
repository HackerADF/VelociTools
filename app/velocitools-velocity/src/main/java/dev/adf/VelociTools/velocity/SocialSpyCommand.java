package dev.adf.VelociTools.velocity;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import dev.adf.VelociTools.common.messages.Messages;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class SocialSpyCommand implements SimpleCommand {

    private final VelociToolsVelocity plugin;
    private final Set<UUID> spying = ConcurrentHashMap.newKeySet();

    public SocialSpyCommand(VelociToolsVelocity plugin) {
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

        if (spying.remove(player.getUniqueId())) {
            player.sendMessage(legacy.deserialize(msgs.get("socialspy.disabled")));
        } else {
            spying.add(player.getUniqueId());
            player.sendMessage(legacy.deserialize(msgs.get("socialspy.enabled")));
        }
    }

    boolean isSpying(UUID uuid) {
        return spying.contains(uuid);
    }

    Set<UUID> getSpyingPlayers() {
        return Collections.unmodifiableSet(spying);
    }

    @Override
    public CompletableFuture<List<String>> suggestAsync(Invocation invocation) {
        return CompletableFuture.completedFuture(Collections.emptyList());
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission("velocitools.socialspy");
    }
}
