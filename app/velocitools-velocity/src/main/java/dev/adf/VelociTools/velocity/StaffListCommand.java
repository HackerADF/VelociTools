package dev.adf.VelociTools.velocity;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import dev.adf.VelociTools.common.config.StaffChatConfig;
import dev.adf.VelociTools.common.messages.Messages;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.*;
import java.util.concurrent.CompletableFuture;

public class StaffListCommand implements SimpleCommand {

    private final VelociToolsVelocity plugin;

    public StaffListCommand(VelociToolsVelocity plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(Invocation invocation) {
        Messages msgs = plugin.getMessages();
        StaffChatConfig scConfig = plugin.getStaffChatConfig();
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacyAmpersand();

        // Collect staff members grouped by their LuckPerms group
        Map<String, List<StaffInfo>> staffByGroup = new LinkedHashMap<>();

        for (Player player : plugin.getProxy().getAllPlayers()) {
            if (!player.hasPermission("velocitools.staff")) continue;

            String group = plugin.resolvePlayerGroup(player);
            String server = player.getCurrentServer()
                    .map(c -> c.getServerInfo().getName())
                    .orElse("unknown");
            long serverTime = System.currentTimeMillis() - plugin.getServerJoinTime(player.getUniqueId());

            staffByGroup.computeIfAbsent(group, k -> new ArrayList<>())
                    .add(new StaffInfo(player.getUsername(), server, serverTime, group));
        }

        if (staffByGroup.isEmpty()) {
            invocation.source().sendMessage(legacy.deserialize(msgs.get("stafflist.empty")));
            return;
        }

        // Count total staff
        int totalStaff = staffByGroup.values().stream().mapToInt(List::size).sum();

        // Send header
        invocation.source().sendMessage(legacy.deserialize(
                msgs.get("stafflist.header", "count", String.valueOf(totalStaff))));

        // Send staff by group using configurable group order
        List<String> groupOrder = scConfig.getGroupOrder();
        Set<String> printed = new HashSet<>();

        // Print groups in configured order first
        for (String group : groupOrder) {
            if (staffByGroup.containsKey(group)) {
                printGroup(invocation, msgs, scConfig, legacy, group, staffByGroup.get(group));
                printed.add(group);
            }
        }

        // Print any remaining groups not in the configured order
        for (Map.Entry<String, List<StaffInfo>> entry : staffByGroup.entrySet()) {
            if (!printed.contains(entry.getKey())) {
                printGroup(invocation, msgs, scConfig, legacy, entry.getKey(), entry.getValue());
            }
        }
    }

    private void printGroup(Invocation invocation, Messages msgs, StaffChatConfig scConfig,
                           LegacyComponentSerializer legacy, String group, List<StaffInfo> staff) {
        // Get group display format
        String groupFormat = scConfig.getStaffListGroupFormat(group);
        String groupHeader = groupFormat.replace("{group}", group)
                .replace("{count}", String.valueOf(staff.size()));
        invocation.source().sendMessage(legacy.deserialize(groupHeader));

        // Print each staff member
        String entryFormat = msgs.get("stafflist.entry");
        for (StaffInfo info : staff) {
            String entry = entryFormat
                    .replace("{player}", info.name)
                    .replace("{server}", info.server)
                    .replace("{time}", formatDuration(info.serverTime))
                    .replace("{group}", info.group);
            invocation.source().sendMessage(legacy.deserialize(entry));
        }
    }

    private String formatDuration(long ms) {
        long totalSeconds = ms / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;

        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }

    @Override
    public CompletableFuture<List<String>> suggestAsync(Invocation invocation) {
        return CompletableFuture.completedFuture(Collections.emptyList());
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission("velocitools.stafflist");
    }

    private record StaffInfo(String name, String server, long serverTime, String group) {}
}
