package dev.adf.VelociTools.bukkit;

import dev.adf.VelociTools.common.model.NetworkSnapshot;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

import java.util.Map;

public class VelociToolsExpansion extends PlaceholderExpansion {

    private final VelociToolsBukkit plugin;

    public VelociToolsExpansion(VelociToolsBukkit plugin) {
        this.plugin = plugin;
    }

    @Override public String getIdentifier() { return "velocitools"; }
    @Override public String getAuthor() { return "ADF"; }
    @Override public String getVersion() { return "1.0.0"; }
    @Override public boolean persist() { return true; }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        NetworkSnapshot s = plugin.snapshot();
        if (s == null) return "0";

        // %velocitools_global_online%
        if (params.equalsIgnoreCase("global_online")) {
            return String.valueOf(s.globalOnline);
        }

        // %velocitools_proxy_uptime%
        if (params.equalsIgnoreCase("proxy_uptime")) {
            return formatDuration(s.proxyUptimeMs);
        }

        // %velocitools_staff_online%
        if (params.equalsIgnoreCase("staff_online")) {
            return String.valueOf(s.onlineStaff != null ? s.onlineStaff.size() : 0);
        }

        // %velocitools_server_online_<server>%
        if (params.toLowerCase().startsWith("server_online_")) {
            String server = params.substring("server_online_".length());
            Map<String, Integer> m = s.serverOnline;
            if (m == null) return "0";
            return String.valueOf(m.getOrDefault(server, 0));
        }

        // %velocitools_server_players_<server>%
        if (params.toLowerCase().startsWith("server_players_")) {
            String server = params.substring("server_players_".length());
            if (s.serverPlayers == null) return "";
            java.util.List<String> players = s.serverPlayers.get(server);
            if (players == null || players.isEmpty()) return "";
            return String.join(", ", players);
        }

        return null;
    }

    private String formatDuration(long ms) {
        long s = ms / 1000;
        long h = s / 3600; s %= 3600;
        long m = s / 60; s %= 60;
        return h + "h " + m + "m " + s + "s";
    }
}
