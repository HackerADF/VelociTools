package dev.adf.VelociTools.bukkit;

import dev.adf.VelociTools.common.messages.Messages;
import dev.adf.VelociTools.common.model.NetworkSnapshot;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class VelociToolsCommandBukkit implements CommandExecutor, TabCompleter {

    private final VelociToolsBukkit plugin;

    public VelociToolsCommandBukkit(VelociToolsBukkit plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "status" -> handleStatus(sender);
            case "servers" -> handleServers(sender);
            case "list" -> handleList(sender);
            case "find" -> handleFind(sender, args);
            case "reload" -> handleReload(sender);
            default -> sendUsage(sender);
        }
        return true;
    }

    private void sendUsage(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "VelociTools Commands");
        sender.sendMessage(ChatColor.YELLOW + " /vt status" + ChatColor.GRAY + " - Network overview");
        sender.sendMessage(ChatColor.YELLOW + " /vt servers" + ChatColor.GRAY + " - Per-server player counts");
        sender.sendMessage(ChatColor.YELLOW + " /vt list" + ChatColor.GRAY + " - All players grouped by server");
        sender.sendMessage(ChatColor.YELLOW + " /vt find <player>" + ChatColor.GRAY + " - Find which server a player is on");
        sender.sendMessage(ChatColor.YELLOW + " /vt reload" + ChatColor.GRAY + " - Reload configuration and messages");
    }

    private void handleStatus(CommandSender sender) {
        if (!sender.hasPermission("velocitools.command.status")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return;
        }

        NetworkSnapshot snap = plugin.snapshot();
        if (snap == null) {
            sender.sendMessage(ChatColor.RED + "No network data available yet.");
            return;
        }

        sender.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "Network Status");
        sender.sendMessage(ChatColor.GRAY + " Online: " + ChatColor.WHITE + snap.globalOnline);
        int serverCount = snap.serverOnline != null ? snap.serverOnline.size() : 0;
        sender.sendMessage(ChatColor.GRAY + " Servers: " + ChatColor.WHITE + serverCount);

        int staffCount = snap.onlineStaff != null ? snap.onlineStaff.size() : 0;
        String staffNames = (snap.onlineStaff != null && !snap.onlineStaff.isEmpty())
                ? " (" + String.join(", ", snap.onlineStaff) + ")"
                : "";
        sender.sendMessage(ChatColor.GRAY + " Staff: " + ChatColor.WHITE + staffCount
                + ChatColor.DARK_GRAY + staffNames);
        sender.sendMessage(ChatColor.GRAY + " Uptime: " + ChatColor.WHITE + formatDuration(snap.proxyUptimeMs));
    }

    private void handleServers(CommandSender sender) {
        if (!sender.hasPermission("velocitools.command.servers")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return;
        }

        NetworkSnapshot snap = plugin.snapshot();
        if (snap == null || snap.serverOnline == null) {
            sender.sendMessage(ChatColor.RED + "No network data available yet.");
            return;
        }

        sender.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "Server List");

        snap.serverOnline.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(entry -> sender.sendMessage(
                        ChatColor.YELLOW + " " + entry.getKey()
                                + ChatColor.DARK_GRAY + " - "
                                + ChatColor.WHITE + entry.getValue() + " player"
                                + (entry.getValue() != 1 ? "s" : "")));

        sender.sendMessage(ChatColor.GRAY + " Total: " + snap.globalOnline);
    }

    private void handleList(CommandSender sender) {
        if (!sender.hasPermission("velocitools.command.list")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return;
        }

        NetworkSnapshot snap = plugin.snapshot();
        Messages msgs = plugin.messages();
        if (snap == null || snap.serverPlayers == null || msgs == null) {
            sender.sendMessage(ChatColor.RED + "No network data available yet.");
            return;
        }

        String header = msgs.get("commands.list.header", "total", String.valueOf(snap.globalOnline));
        sender.sendMessage(ChatColor.translateAlternateColorCodes('&', header));

        if (snap.serverPlayers.isEmpty()) {
            sender.sendMessage(ChatColor.translateAlternateColorCodes('&',
                    msgs.get("commands.list.no_players")));
            return;
        }

        snap.serverPlayers.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()))
                .forEach(entry -> {
                    java.util.List<String> players = entry.getValue();
                    String line;
                    if (players.isEmpty()) {
                        line = msgs.get("commands.list.empty_server", "name", entry.getKey());
                    } else {
                        line = msgs.get("commands.list.server",
                                "name", entry.getKey(),
                                "count", String.valueOf(players.size()),
                                "players", String.join(", ", players));
                    }
                    sender.sendMessage(ChatColor.translateAlternateColorCodes('&', line));
                });
    }

    private void handleFind(CommandSender sender, String[] args) {
        if (!sender.hasPermission("velocitools.command.find")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return;
        }

        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: /vt find <player>");
            return;
        }

        NetworkSnapshot snap = plugin.snapshot();
        if (snap == null || snap.serverPlayers == null) {
            sender.sendMessage(ChatColor.RED + "No network data available yet.");
            return;
        }

        String target = args[1].toLowerCase();
        for (Map.Entry<String, List<String>> entry : snap.serverPlayers.entrySet()) {
            for (String name : entry.getValue()) {
                if (name.equalsIgnoreCase(target)) {
                    sender.sendMessage(ChatColor.WHITE + name
                            + ChatColor.GRAY + " is on "
                            + ChatColor.YELLOW + entry.getKey());
                    return;
                }
            }
        }

        sender.sendMessage(ChatColor.RED + "Player '" + args[1] + "' is not online.");
    }

    private void handleReload(CommandSender sender) {
        if (!sender.hasPermission("velocitools.command.reload")) {
            sender.sendMessage(ChatColor.RED + "No permission.");
            return;
        }

        plugin.reloadConfig();
        sender.sendMessage(ChatColor.GREEN + "VelociTools configuration reloaded.");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length <= 1) {
            String partial = args.length == 1 ? args[0].toLowerCase() : "";
            return Stream.of("status", "servers", "list", "find", "reload")
                    .filter(s -> s.startsWith(partial))
                    .collect(Collectors.toList());
        }

        if (args[0].equalsIgnoreCase("find") && args.length == 2) {
            NetworkSnapshot snap = plugin.snapshot();
            if (snap != null && snap.serverPlayers != null) {
                String partial = args[1].toLowerCase();
                return snap.serverPlayers.values().stream()
                        .flatMap(List::stream)
                        .filter(name -> name.toLowerCase().startsWith(partial))
                        .collect(Collectors.toList());
            }
        }

        return Collections.emptyList();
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
