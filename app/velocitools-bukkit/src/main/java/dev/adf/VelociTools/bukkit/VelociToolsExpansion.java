package dev.adf.VelociTools.bukkit;

import dev.adf.VelociTools.common.messages.PlaceholderFormats;
import dev.adf.VelociTools.common.model.NetworkSnapshot;
import dev.adf.VelociTools.common.model.ServerHealth;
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
        PlaceholderFormats fmt = plugin.placeholderFormats();

        // %velocitools_global_online%
        if (params.equalsIgnoreCase("global_online")) {
            String raw = s != null ? String.valueOf(s.globalOnline) : null;
            return fmt != null ? fmt.format("global_online", raw) : (raw != null ? raw : "0");
        }

        // %velocitools_proxy_uptime%
        if (params.equalsIgnoreCase("proxy_uptime")) {
            String raw = s != null ? formatDuration(s.proxyUptimeMs) : null;
            return fmt != null ? fmt.format("proxy_uptime", raw) : (raw != null ? raw : "0s");
        }

        // %velocitools_staff_online%
        if (params.equalsIgnoreCase("staff_online")) {
            String raw = s != null ? String.valueOf(s.onlineStaff != null ? s.onlineStaff.size() : 0) : null;
            return fmt != null ? fmt.format("staff_online", raw) : (raw != null ? raw : "0");
        }

        // %velocitools_staff_list%
        if (params.equalsIgnoreCase("staff_list")) {
            String raw = (s != null && s.onlineStaff != null && !s.onlineStaff.isEmpty())
                    ? String.join(", ", s.onlineStaff)
                    : null;
            return fmt != null ? fmt.format("staff_list", raw) : (raw != null ? raw : "");
        }

        // %velocitools_server_online_<server>%
        if (params.toLowerCase().startsWith("server_online_")) {
            String server = params.substring("server_online_".length());
            String raw = null;
            if (s != null && s.serverOnline != null) {
                raw = String.valueOf(s.serverOnline.getOrDefault(server, 0));
            }
            return fmt != null ? fmt.format("server_online", raw) : (raw != null ? raw : "0");
        }

        // %velocitools_server_players_<server>%
        if (params.toLowerCase().startsWith("server_players_")) {
            String server = params.substring("server_players_".length());
            String raw = null;
            if (s != null && s.serverPlayers != null) {
                java.util.List<String> players = s.serverPlayers.get(server);
                if (players != null && !players.isEmpty()) {
                    raw = String.join(", ", players);
                }
            }
            return fmt != null ? fmt.format("server_players", raw) : (raw != null ? raw : "");
        }

        // %velocitools_server_tps_<server>%
        if (params.toLowerCase().startsWith("server_tps_")) {
            String server = params.substring("server_tps_".length());
            String raw = null;
            if (s != null && s.serverHealth != null) {
                ServerHealth h = s.serverHealth.get(server);
                if (h != null) raw = String.format("%.1f", h.tps);
            }
            return fmt != null ? fmt.format("server_tps", raw) : (raw != null ? raw : "?");
        }

        // %velocitools_server_memory_<server>%
        if (params.toLowerCase().startsWith("server_memory_")) {
            String server = params.substring("server_memory_".length());
            String raw = null;
            if (s != null && s.serverHealth != null) {
                ServerHealth h = s.serverHealth.get(server);
                if (h != null) raw = h.memoryUsedMB + "/" + h.memoryMaxMB + "MB";
            }
            return fmt != null ? fmt.format("server_memory", raw) : (raw != null ? raw : "?");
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
