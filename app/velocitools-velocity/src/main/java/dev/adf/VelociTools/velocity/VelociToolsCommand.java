package dev.adf.VelociTools.velocity;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import dev.adf.VelociTools.common.model.Broadcast;
import dev.adf.VelociTools.common.model.NetworkSnapshot;
import dev.adf.VelociTools.common.messages.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class VelociToolsCommand implements SimpleCommand {

    private final VelociToolsVelocity plugin;

    public VelociToolsCommand(VelociToolsVelocity plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(Invocation invocation) {
        String[] args = invocation.arguments();

        if (args.length == 0) {
            sendUsage(invocation);
            return;
        }

        switch (args[0].toLowerCase()) {
            case "status" -> handleStatus(invocation);
            case "servers" -> handleServers(invocation);
            case "list" -> handleList(invocation);
            case "find" -> handleFind(invocation, args);
            case "history" -> handleHistory(invocation, args);
            case "kick" -> handleKick(invocation, args);
            case "broadcast" -> handleBroadcast(invocation, args);
            case "reload" -> handleReload(invocation);
            default -> sendUsage(invocation);
        }
    }

    private void sendUsage(Invocation invocation) {
        invocation.source().sendMessage(
                Component.text("VelociTools Commands", NamedTextColor.GOLD, TextDecoration.BOLD));
        invocation.source().sendMessage(
                Component.text(" /vt status", NamedTextColor.YELLOW)
                        .append(Component.text(" - Network overview", NamedTextColor.GRAY)));
        invocation.source().sendMessage(
                Component.text(" /vt servers", NamedTextColor.YELLOW)
                        .append(Component.text(" - Per-server player counts", NamedTextColor.GRAY)));
        invocation.source().sendMessage(
                Component.text(" /vt list", NamedTextColor.YELLOW)
                        .append(Component.text(" - All players grouped by server", NamedTextColor.GRAY)));
        invocation.source().sendMessage(
                Component.text(" /vt find <player>", NamedTextColor.YELLOW)
                        .append(Component.text(" - Find which server a player is on", NamedTextColor.GRAY)));
        invocation.source().sendMessage(
                Component.text(" /vt history <player>", NamedTextColor.YELLOW)
                        .append(Component.text(" - Player connection history", NamedTextColor.GRAY)));
        invocation.source().sendMessage(
                Component.text(" /vt kick <player> [reason]", NamedTextColor.YELLOW)
                        .append(Component.text(" - Kick a player from the network", NamedTextColor.GRAY)));
        invocation.source().sendMessage(
                Component.text(" /vt broadcast [-s <server>] <message>", NamedTextColor.YELLOW)
                        .append(Component.text(" - Broadcast to all/specific servers", NamedTextColor.GRAY)));
        invocation.source().sendMessage(
                Component.text(" /vt reload", NamedTextColor.YELLOW)
                        .append(Component.text(" - Reload configuration and messages", NamedTextColor.GRAY)));
    }

    private void handleStatus(Invocation invocation) {
        if (!invocation.source().hasPermission("velocitools.command.status")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        NetworkSnapshot snap = plugin.buildSnapshot();

        invocation.source().sendMessage(
                Component.text("Network Status", NamedTextColor.GOLD, TextDecoration.BOLD));
        invocation.source().sendMessage(
                Component.text(" Online: ", NamedTextColor.GRAY)
                        .append(Component.text(snap.globalOnline, NamedTextColor.WHITE)));
        invocation.source().sendMessage(
                Component.text(" Servers: ", NamedTextColor.GRAY)
                        .append(Component.text(snap.serverOnline.size(), NamedTextColor.WHITE)));
        invocation.source().sendMessage(
                Component.text(" Staff: ", NamedTextColor.GRAY)
                        .append(Component.text(snap.onlineStaff.size(), NamedTextColor.WHITE))
                        .append(Component.text(snap.onlineStaff.isEmpty() ? "" :
                                " (" + String.join(", ", snap.onlineStaff) + ")", NamedTextColor.DARK_GRAY)));
        invocation.source().sendMessage(
                Component.text(" Uptime: ", NamedTextColor.GRAY)
                        .append(Component.text(formatDuration(snap.proxyUptimeMs), NamedTextColor.WHITE)));
    }

    private void handleServers(Invocation invocation) {
        if (!invocation.source().hasPermission("velocitools.command.servers")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        NetworkSnapshot snap = plugin.buildSnapshot();

        invocation.source().sendMessage(
                Component.text("Server List", NamedTextColor.GOLD, TextDecoration.BOLD));

        snap.serverOnline.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(entry -> invocation.source().sendMessage(
                        Component.text(" " + entry.getKey(), NamedTextColor.YELLOW)
                                .append(Component.text(" - ", NamedTextColor.DARK_GRAY))
                                .append(Component.text(entry.getValue() + " player" +
                                        (entry.getValue() != 1 ? "s" : ""), NamedTextColor.WHITE))));

        invocation.source().sendMessage(
                Component.text(" Total: " + snap.globalOnline, NamedTextColor.GRAY));
    }

    private void handleList(Invocation invocation) {
        if (!invocation.source().hasPermission("velocitools.command.list")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        NetworkSnapshot snap = plugin.buildSnapshot();
        Messages msgs = plugin.getMessages();
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacyAmpersand();

        String header = msgs.get("commands.list.header", "total", String.valueOf(snap.globalOnline));
        invocation.source().sendMessage(legacy.deserialize(header));

        if (snap.serverPlayers == null || snap.serverPlayers.isEmpty()) {
            invocation.source().sendMessage(legacy.deserialize(msgs.get("commands.list.no_players")));
            return;
        }

        snap.serverPlayers.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()))
                .forEach(entry -> {
                    List<String> players = entry.getValue();
                    if (players.isEmpty()) {
                        String line = msgs.get("commands.list.empty_server", "name", entry.getKey());
                        invocation.source().sendMessage(legacy.deserialize(line));
                    } else {
                        String line = msgs.get("commands.list.server",
                                "name", entry.getKey(),
                                "count", String.valueOf(players.size()),
                                "players", String.join(", ", players));
                        invocation.source().sendMessage(legacy.deserialize(line));
                    }
                });
    }

    private void handleFind(Invocation invocation, String[] args) {
        if (!invocation.source().hasPermission("velocitools.command.find")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        if (args.length < 2) {
            invocation.source().sendMessage(
                    Component.text("Usage: /vt find <player>", NamedTextColor.RED));
            return;
        }

        String target = args[1].toLowerCase();
        Optional<Player> found = plugin.getProxy().getPlayer(target);

        if (found.isEmpty()) {
            invocation.source().sendMessage(
                    Component.text("Player '" + args[1] + "' is not online.", NamedTextColor.RED));
            return;
        }

        Player player = found.get();
        String serverName = player.getCurrentServer()
                .map(conn -> conn.getServerInfo().getName())
                .orElse("unknown");

        invocation.source().sendMessage(
                Component.text(player.getUsername(), NamedTextColor.WHITE)
                        .append(Component.text(" is on ", NamedTextColor.GRAY))
                        .append(Component.text(serverName, NamedTextColor.YELLOW)));
    }

    private void handleHistory(Invocation invocation, String[] args) {
        if (!invocation.source().hasPermission("velocitools.command.history")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        if (args.length < 2) {
            invocation.source().sendMessage(
                    Component.text("Usage: /vt history <player>", NamedTextColor.RED));
            return;
        }

        String target = args[1];

        // Find UUID by name from online players first
        Optional<Player> onlinePlayer = plugin.getProxy().getPlayer(target);
        UUID targetUuid = onlinePlayer.map(Player::getUniqueId).orElse(null);

        if (targetUuid == null) {
            // Try searching history keys by checking all tracked players
            // (player may have disconnected but history is still in memory)
            targetUuid = plugin.findUuidByName(target);
        }

        if (targetUuid == null) {
            invocation.source().sendMessage(
                    Component.text("No history found for '" + target + "'.", NamedTextColor.RED));
            return;
        }

        Deque<String> entries = plugin.getHistory(targetUuid);
        if (entries == null || entries.isEmpty()) {
            invocation.source().sendMessage(
                    Component.text("No history entries for '" + target + "'.", NamedTextColor.RED));
            return;
        }

        invocation.source().sendMessage(
                Component.text("History for " + target, NamedTextColor.GOLD, TextDecoration.BOLD)
                        .append(Component.text(" (" + entries.size() + " entries)", NamedTextColor.DARK_GRAY)));

        int shown = 0;
        for (String entry : entries) {
            if (shown >= 20) {
                invocation.source().sendMessage(
                        Component.text(" ... and " + (entries.size() - 20) + " more", NamedTextColor.DARK_GRAY));
                break;
            }
            invocation.source().sendMessage(formatHistoryEntry(entry));
            shown++;
        }
    }

    private void handleKick(Invocation invocation, String[] args) {
        if (!invocation.source().hasPermission("velocitools.command.kick")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        if (args.length < 2) {
            invocation.source().sendMessage(
                    Component.text("Usage: /vt kick <player> [reason]", NamedTextColor.RED));
            return;
        }

        Messages msgs = plugin.getMessages();
        Optional<Player> target = plugin.getProxy().getPlayer(args[1]);
        if (target.isEmpty()) {
            invocation.source().sendMessage(
                    Component.text("Player '" + args[1] + "' is not online.", NamedTextColor.RED));
            return;
        }

        String reason = args.length > 2
                ? String.join(" ", Arrays.copyOfRange(args, 2, args.length))
                : msgs.get("commands.kick.default_reason");

        String kickScreen = msgs.get("commands.kick.screen", "reason", reason);
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacyAmpersand();
        target.get().disconnect(legacy.deserialize(kickScreen));

        String success = msgs.get("commands.kick.success", "player", target.get().getUsername());
        invocation.source().sendMessage(legacy.deserialize(success));
    }

    private void handleBroadcast(Invocation invocation, String[] args) {
        if (!invocation.source().hasPermission("velocitools.command.broadcast")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        if (args.length < 2) {
            invocation.source().sendMessage(
                    Component.text("Usage: /vt broadcast [-s <server>] <message>", NamedTextColor.RED));
            return;
        }

        Messages msgs = plugin.getMessages();
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacyAmpersand();

        String targetServer = null;
        int messageStart = 1;

        // Parse -s <server> flag
        if (args[1].equalsIgnoreCase("-s")) {
            if (args.length < 4) {
                invocation.source().sendMessage(
                        Component.text("Usage: /vt broadcast -s <server> <message>", NamedTextColor.RED));
                return;
            }
            targetServer = args[2];

            // Validate server exists
            if (plugin.getProxy().getServer(targetServer).isEmpty()) {
                invocation.source().sendMessage(
                        Component.text("Server '" + targetServer + "' not found.", NamedTextColor.RED));
                return;
            }

            // Check per-server permission
            String serverPerm = "velocitools.command.broadcast." + targetServer.toLowerCase();
            if (!invocation.source().hasPermission("velocitools.command.broadcast.all")
                    && !invocation.source().hasPermission(serverPerm)) {
                invocation.source().sendMessage(
                        Component.text("No permission to broadcast to that server.", NamedTextColor.RED));
                return;
            }

            messageStart = 3;
        }

        String message = String.join(" ", Arrays.copyOfRange(args, messageStart, args.length));
        String senderName = (invocation.source() instanceof Player p)
                ? p.getUsername() : "Console";

        plugin.sendBroadcast(new Broadcast(message, senderName, targetServer));

        if (targetServer != null) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.broadcast.sent_server", "server", targetServer)));
        } else {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.broadcast.sent")));
        }
    }

    private void handleReload(Invocation invocation) {
        if (!invocation.source().hasPermission("velocitools.command.reload")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        plugin.reload();
        invocation.source().sendMessage(
                Component.text("VelociTools configuration reloaded.", NamedTextColor.GREEN));
    }

    private Component formatHistoryEntry(String entry) {
        // Format: "connect:serverName@2024-01-01T00:00:00Z" or "disconnect@2024-01-01T00:00:00Z"
        if (entry.startsWith("connect:")) {
            String rest = entry.substring("connect:".length());
            int at = rest.indexOf('@');
            String server = at >= 0 ? rest.substring(0, at) : rest;
            String time = at >= 0 ? rest.substring(at + 1) : "";
            return Component.text(" + ", NamedTextColor.GREEN)
                    .append(Component.text(server, NamedTextColor.WHITE))
                    .append(Component.text(" " + time, NamedTextColor.DARK_GRAY));
        } else if (entry.startsWith("disconnect")) {
            int at = entry.indexOf('@');
            String time = at >= 0 ? entry.substring(at + 1) : "";
            return Component.text(" - ", NamedTextColor.RED)
                    .append(Component.text("disconnected", NamedTextColor.WHITE))
                    .append(Component.text(" " + time, NamedTextColor.DARK_GRAY));
        }
        return Component.text(" ? " + entry, NamedTextColor.GRAY);
    }

    @Override
    public CompletableFuture<List<String>> suggestAsync(Invocation invocation) {
        String[] args = invocation.arguments();

        if (args.length <= 1) {
            String partial = args.length == 1 ? args[0].toLowerCase() : "";
            return CompletableFuture.completedFuture(
                    Stream.of("status", "servers", "list", "find", "history", "kick", "broadcast", "reload")
                            .filter(s -> s.startsWith(partial))
                            .collect(Collectors.toList()));
        }

        String sub = args[0].toLowerCase();
        if ((sub.equals("history") || sub.equals("find") || sub.equals("kick"))
                && args.length == 2) {
            String partial = args[1].toLowerCase();
            return CompletableFuture.completedFuture(
                    plugin.getProxy().getAllPlayers().stream()
                            .map(Player::getUsername)
                            .filter(name -> name.toLowerCase().startsWith(partial))
                            .collect(Collectors.toList()));
        }

        if (sub.equals("broadcast")) {
            // /vt broadcast <arg1> ...
            if (args.length == 2) {
                String partial = args[1].toLowerCase();
                return CompletableFuture.completedFuture(
                        Stream.of("-s")
                                .filter(s -> s.startsWith(partial))
                                .collect(Collectors.toList()));
            }
            // /vt broadcast -s <server>
            if (args.length == 3 && args[1].equalsIgnoreCase("-s")) {
                String partial = args[2].toLowerCase();
                return CompletableFuture.completedFuture(
                        plugin.getProxy().getAllServers().stream()
                                .map(s -> s.getServerInfo().getName())
                                .filter(name -> name.toLowerCase().startsWith(partial))
                                .collect(Collectors.toList()));
            }
        }

        return CompletableFuture.completedFuture(Collections.emptyList());
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission("velocitools.command");
    }

    private static String formatDuration(long ms) {
        long totalSeconds = ms / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;

        if (hours > 0) return hours + "h " + minutes + "m " + seconds + "s";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }
}
