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
            case "send" -> handleSend(invocation, args);
            case "sendall" -> handleSendAll(invocation, args);
            case "broadcast" -> handleBroadcast(invocation, args);
            case "maintenance" -> handleMaintenance(invocation, args);
            case "whitelist" -> handleWhitelist(invocation, args);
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
                Component.text(" /vt send <player> <server>", NamedTextColor.YELLOW)
                        .append(Component.text(" - Send a player to a server", NamedTextColor.GRAY)));
        invocation.source().sendMessage(
                Component.text(" /vt sendall <from> <to>", NamedTextColor.YELLOW)
                        .append(Component.text(" - Move all players between servers", NamedTextColor.GRAY)));
        invocation.source().sendMessage(
                Component.text(" /vt broadcast [-s <server>] <message>", NamedTextColor.YELLOW)
                        .append(Component.text(" - Broadcast to all/specific servers", NamedTextColor.GRAY)));
        invocation.source().sendMessage(
                Component.text(" /vt maintenance [server|status]", NamedTextColor.YELLOW)
                        .append(Component.text(" - Toggle maintenance mode", NamedTextColor.GRAY)));
        invocation.source().sendMessage(
                Component.text(" /vt whitelist <server> <on|off|add|remove|list>", NamedTextColor.YELLOW)
                        .append(Component.text(" - Per-server whitelist", NamedTextColor.GRAY)));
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

    private void handleSend(Invocation invocation, String[] args) {
        if (!invocation.source().hasPermission("velocitools.command.send")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        Messages msgs = plugin.getMessages();
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacyAmpersand();

        if (args.length < 3) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.send.usage")));
            return;
        }

        Optional<Player> targetOpt = plugin.getProxy().getPlayer(args[1]);
        if (targetOpt.isEmpty()) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.send.player_not_found", "player", args[1])));
            return;
        }

        Optional<RegisteredServer> serverOpt = plugin.getProxy().getServer(args[2]);
        if (serverOpt.isEmpty()) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.send.server_not_found", "server", args[2])));
            return;
        }

        Player target = targetOpt.get();
        RegisteredServer server = serverOpt.get();

        String currentServer = target.getCurrentServer()
                .map(c -> c.getServerInfo().getName()).orElse("");
        if (currentServer.equalsIgnoreCase(server.getServerInfo().getName())) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.send.already_on", "player", target.getUsername(), "server", server.getServerInfo().getName())));
            return;
        }

        target.createConnectionRequest(server).fireAndForget();
        invocation.source().sendMessage(legacy.deserialize(
                msgs.get("commands.send.success", "player", target.getUsername(), "server", server.getServerInfo().getName())));
    }

    private void handleSendAll(Invocation invocation, String[] args) {
        if (!invocation.source().hasPermission("velocitools.command.sendall")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        Messages msgs = plugin.getMessages();
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacyAmpersand();

        if (args.length < 3) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.sendall.usage")));
            return;
        }

        Optional<RegisteredServer> fromOpt = plugin.getProxy().getServer(args[1]);
        if (fromOpt.isEmpty()) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.sendall.server_not_found", "server", args[1])));
            return;
        }

        Optional<RegisteredServer> toOpt = plugin.getProxy().getServer(args[2]);
        if (toOpt.isEmpty()) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.sendall.server_not_found", "server", args[2])));
            return;
        }

        RegisteredServer from = fromOpt.get();
        RegisteredServer to = toOpt.get();

        if (from.getServerInfo().getName().equalsIgnoreCase(to.getServerInfo().getName())) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.sendall.same_server")));
            return;
        }

        Collection<Player> players = from.getPlayersConnected();
        if (players.isEmpty()) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.sendall.no_players", "server", from.getServerInfo().getName())));
            return;
        }

        int count = players.size();
        players.forEach(p -> p.createConnectionRequest(to).fireAndForget());

        invocation.source().sendMessage(legacy.deserialize(
                msgs.get("commands.sendall.success",
                        "count", String.valueOf(count),
                        "from", from.getServerInfo().getName(),
                        "to", to.getServerInfo().getName())));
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

    private void handleMaintenance(Invocation invocation, String[] args) {
        if (!invocation.source().hasPermission("velocitools.command.maintenance")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        Messages msgs = plugin.getMessages();
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacyAmpersand();
        MaintenanceManager maint = plugin.getMaintenance();

        if (args.length < 2) {
            // Toggle network-wide maintenance
            boolean enabled = maint.toggleNetwork();
            if (enabled) {
                invocation.source().sendMessage(legacy.deserialize(
                        msgs.get("commands.maintenance.network_enabled")));
                // Kick non-bypass players
                for (Player p : plugin.getProxy().getAllPlayers()) {
                    if (!p.hasPermission("velocitools.maintenance.bypass")) {
                        String kickMsg = msgs.get("commands.maintenance.kick_network");
                        p.disconnect(legacy.deserialize(kickMsg));
                    }
                }
            } else {
                invocation.source().sendMessage(legacy.deserialize(
                        msgs.get("commands.maintenance.network_disabled")));
            }
            return;
        }

        String sub = args[1].toLowerCase();

        if (sub.equals("status")) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.maintenance.status_header")));

            String networkState = maint.isNetworkMaintenance() ? "&aENABLED" : "&cDISABLED";
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.maintenance.status_network", "state", networkState)));

            Set<String> servers = maint.getServersInMaintenance();
            if (servers.isEmpty()) {
                invocation.source().sendMessage(legacy.deserialize(
                        msgs.get("commands.maintenance.status_none")));
            } else {
                invocation.source().sendMessage(legacy.deserialize(
                        msgs.get("commands.maintenance.status_servers", "list", String.join(", ", servers))));
            }
            return;
        }

        // Toggle specific server
        String serverName = args[1];
        Optional<RegisteredServer> serverOpt = plugin.getProxy().getServer(serverName);
        if (serverOpt.isEmpty()) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.maintenance.server_not_found", "server", serverName)));
            return;
        }

        String actualName = serverOpt.get().getServerInfo().getName();
        boolean enabled = maint.toggleServer(actualName);

        if (enabled) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.maintenance.server_enabled", "server", actualName)));
            // Kick non-bypass players from that server
            for (Player p : serverOpt.get().getPlayersConnected()) {
                if (!p.hasPermission("velocitools.maintenance.bypass")) {
                    String fallback = plugin.getProxy().getConfiguration().getAttemptConnectionOrder().stream()
                            .filter(s -> !s.equalsIgnoreCase(actualName) && !maint.isServerMaintenance(s))
                            .findFirst().orElse(null);
                    if (fallback != null) {
                        plugin.getProxy().getServer(fallback).ifPresent(fb -> {
                            p.createConnectionRequest(fb).fireAndForget();
                            String msg = msgs.get("commands.maintenance.kick_server",
                                    "server", actualName, "fallback", fb.getServerInfo().getName());
                            p.sendMessage(legacy.deserialize(msg));
                        });
                    } else {
                        String msg = msgs.get("commands.maintenance.kick_server_no_fallback", "server", actualName);
                        p.disconnect(legacy.deserialize(msg));
                    }
                }
            }
        } else {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.maintenance.server_disabled", "server", actualName)));
        }
    }

    private void handleWhitelist(Invocation invocation, String[] args) {
        if (!invocation.source().hasPermission("velocitools.command.whitelist")) {
            invocation.source().sendMessage(
                    Component.text("No permission.", NamedTextColor.RED));
            return;
        }

        Messages msgs = plugin.getMessages();
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacyAmpersand();
        WhitelistManager wl = plugin.getWhitelist();

        if (args.length < 3) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.whitelist.usage")));
            return;
        }

        String serverName = args[1];
        Optional<RegisteredServer> serverOpt = plugin.getProxy().getServer(serverName);
        if (serverOpt.isEmpty()) {
            invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.whitelist.server_not_found", "server", serverName)));
            return;
        }

        String actualName = serverOpt.get().getServerInfo().getName();
        String action = args[2].toLowerCase();

        switch (action) {
            case "on" -> {
                if (!wl.isEnforced(actualName)) wl.toggleEnforcement(actualName);
                invocation.source().sendMessage(legacy.deserialize(
                        msgs.get("commands.whitelist.enabled", "server", actualName)));
            }
            case "off" -> {
                if (wl.isEnforced(actualName)) wl.toggleEnforcement(actualName);
                invocation.source().sendMessage(legacy.deserialize(
                        msgs.get("commands.whitelist.disabled", "server", actualName)));
            }
            case "add" -> {
                if (args.length < 4) {
                    invocation.source().sendMessage(legacy.deserialize(
                            msgs.get("commands.whitelist.usage_add")));
                    return;
                }
                String player = args[3];
                if (wl.addPlayer(actualName, player)) {
                    invocation.source().sendMessage(legacy.deserialize(
                            msgs.get("commands.whitelist.added", "player", player, "server", actualName)));
                } else {
                    invocation.source().sendMessage(legacy.deserialize(
                            msgs.get("commands.whitelist.already_added", "player", player, "server", actualName)));
                }
            }
            case "remove" -> {
                if (args.length < 4) {
                    invocation.source().sendMessage(legacy.deserialize(
                            msgs.get("commands.whitelist.usage_remove")));
                    return;
                }
                String player = args[3];
                if (wl.removePlayer(actualName, player)) {
                    invocation.source().sendMessage(legacy.deserialize(
                            msgs.get("commands.whitelist.removed", "player", player, "server", actualName)));
                } else {
                    invocation.source().sendMessage(legacy.deserialize(
                            msgs.get("commands.whitelist.not_found", "player", player, "server", actualName)));
                }
            }
            case "list" -> {
                Set<String> players = wl.getPlayers(actualName);
                boolean enforced = wl.isEnforced(actualName);
                String state = enforced ? "&aENABLED" : "&cDISABLED";
                invocation.source().sendMessage(legacy.deserialize(
                        msgs.get("commands.whitelist.list_header", "server", actualName, "state", state)));
                if (players.isEmpty()) {
                    invocation.source().sendMessage(legacy.deserialize(
                            msgs.get("commands.whitelist.list_empty")));
                } else {
                    invocation.source().sendMessage(legacy.deserialize(
                            msgs.get("commands.whitelist.list_entries", "players", String.join(", ", players))));
                }
            }
            default -> invocation.source().sendMessage(legacy.deserialize(
                    msgs.get("commands.whitelist.usage")));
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
                    Stream.of("status", "servers", "list", "find", "history", "kick", "send", "sendall", "broadcast", "maintenance", "whitelist", "reload")
                            .filter(s -> s.startsWith(partial))
                            .collect(Collectors.toList()));
        }

        String sub = args[0].toLowerCase();
        if ((sub.equals("history") || sub.equals("find") || sub.equals("kick") || sub.equals("send"))
                && args.length == 2) {
            String partial = args[1].toLowerCase();
            return CompletableFuture.completedFuture(
                    plugin.getProxy().getAllPlayers().stream()
                            .map(Player::getUsername)
                            .filter(name -> name.toLowerCase().startsWith(partial))
                            .collect(Collectors.toList()));
        }

        // /vt send <player> <server>
        if (sub.equals("send") && args.length == 3) {
            String partial = args[2].toLowerCase();
            return CompletableFuture.completedFuture(
                    plugin.getProxy().getAllServers().stream()
                            .map(s -> s.getServerInfo().getName())
                            .filter(name -> name.toLowerCase().startsWith(partial))
                            .collect(Collectors.toList()));
        }

        // /vt sendall <from> <to> — both args are server names
        if (sub.equals("sendall") && (args.length == 2 || args.length == 3)) {
            String partial = args[args.length - 1].toLowerCase();
            return CompletableFuture.completedFuture(
                    plugin.getProxy().getAllServers().stream()
                            .map(s -> s.getServerInfo().getName())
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

        // /vt maintenance [status|<server>]
        if (sub.equals("maintenance") && args.length == 2) {
            String partial = args[1].toLowerCase();
            List<String> suggestions = new ArrayList<>();
            if ("status".startsWith(partial)) suggestions.add("status");
            plugin.getProxy().getAllServers().stream()
                    .map(s -> s.getServerInfo().getName())
                    .filter(name -> name.toLowerCase().startsWith(partial))
                    .forEach(suggestions::add);
            return CompletableFuture.completedFuture(suggestions);
        }

        if (sub.equals("whitelist")) {
            // /vt whitelist <server>
            if (args.length == 2) {
                String partial = args[1].toLowerCase();
                return CompletableFuture.completedFuture(
                        plugin.getProxy().getAllServers().stream()
                                .map(s -> s.getServerInfo().getName())
                                .filter(name -> name.toLowerCase().startsWith(partial))
                                .collect(Collectors.toList()));
            }
            // /vt whitelist <server> <action>
            if (args.length == 3) {
                String partial = args[2].toLowerCase();
                return CompletableFuture.completedFuture(
                        Stream.of("on", "off", "add", "remove", "list")
                                .filter(s -> s.startsWith(partial))
                                .collect(Collectors.toList()));
            }
            // /vt whitelist <server> add/remove <player>
            if (args.length == 4 && (args[2].equalsIgnoreCase("add") || args[2].equalsIgnoreCase("remove"))) {
                String partial = args[3].toLowerCase();
                return CompletableFuture.completedFuture(
                        plugin.getProxy().getAllPlayers().stream()
                                .map(Player::getUsername)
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
