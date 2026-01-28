package dev.adf.VelociTools.bukkit;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import dev.adf.VelociTools.common.messages.Messages;
import dev.adf.VelociTools.common.messages.PlaceholderFormats;
import dev.adf.VelociTools.common.model.Broadcast;
import dev.adf.VelociTools.common.model.NetworkSnapshot;
import dev.adf.VelociTools.common.model.ServerHealth;
import dev.adf.VelociTools.common.model.StaffAlert;
import dev.adf.VelociTools.common.model.StaffChat;
import dev.adf.VelociTools.common.util.Json;
import dev.adf.VelociTools.common.config.VelociToolsConfig;
import dev.adf.VelociTools.common.proto.MessageEnvelope;
import dev.adf.VelociTools.common.proto.Protocol;
import dev.adf.VelociTools.common.util.ConfigIO;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

public class VelociToolsBukkit extends JavaPlugin implements PluginMessageListener {
    private VelociToolsConfig cfg;
    private Messages messages;
    private PlaceholderFormats placeholderFormats;

    public static final String CHANNEL = "velocitools:main";
    private final AtomicReference<NetworkSnapshot> cache = new AtomicReference<>(new NetworkSnapshot());

    @Override
    public void onEnable() {
        cfg = ConfigIO.loadOrCreate(getDataFolder());
        messages = Messages.loadOrCreate(getDataFolder(), "messages/en_us.yml");
        placeholderFormats = PlaceholderFormats.loadOrCreate(getDataFolder());

        getServer().getMessenger().registerIncomingPluginChannel(this, CHANNEL, this);
        getServer().getMessenger().registerOutgoingPluginChannel(this, CHANNEL);
        getLogger().info("[Debug] Registered plugin message channel: " + CHANNEL);
        getLogger().info("[Debug] Secret starts with: " + cfg.secret.substring(0, Math.min(8, cfg.secret.length())) + "...");

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new VelociToolsExpansion(this).register();
            getLogger().info("Registered PlaceholderAPI expansion: velocitools");
        } else {
            getLogger().warning("PlaceholderAPI not found; placeholders disabled.");
        }

        if (VelociToolsConfig.DEFAULT_SECRET.equals(cfg.secret)) {
            getLogger().warning("==============================================");
            getLogger().warning("VelociTools is using the DEFAULT SECRET!");
            getLogger().warning("Change 'secret' in plugins/velocitools/config.json");
            getLogger().warning("Use the SAME secret on proxy and all servers.");
            getLogger().warning("==============================================");
        }

        VelociToolsCommandBukkit cmdHandler = new VelociToolsCommandBukkit(this);
        getCommand("vt").setExecutor(cmdHandler);
        getCommand("vt").setTabCompleter(cmdHandler);

        long intervalTicks = Math.max(1, cfg.pushIntervalSeconds) * 20L;
        getServer().getScheduler().runTaskTimer(this, this::sendHealthReport, intervalTicks, intervalTicks);
    }

    @Override
    public void onDisable() {
        getServer().getMessenger().unregisterIncomingPluginChannel(this, CHANNEL);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, CHANNEL);
    }

    public NetworkSnapshot snapshot() {
        return cache.get();
    }

    public Messages messages() {
        return messages;
    }

    public PlaceholderFormats placeholderFormats() {
        return placeholderFormats;
    }

    private void sendHealthReport() {
        if (cfg == null) return;

        // Need at least one online player to send plugin messages
        org.bukkit.entity.Player carrier = Bukkit.getOnlinePlayers().stream().findFirst().orElse(null);
        if (carrier == null) return;

        Runtime rt = Runtime.getRuntime();
        long usedMB = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long maxMB = rt.maxMemory() / (1024 * 1024);

        double tps = 20.0;
        try {
            double[] tpsValues = Bukkit.getServer().getTPS();
            if (tpsValues.length > 0) tps = tpsValues[0]; // 1-minute average
        } catch (Exception ignored) {
            // Non-Paper servers may not support getTPS()
        }

        // Use Bukkit server name from server.properties (or fallback)
        String serverName = getServer().getName();
        // Velocity knows the server name from its config; use a sensible fallback
        // The actual server name in Velocity's config is what matters for matching
        ServerHealth health = new ServerHealth(serverName, Math.min(tps, 20.0), usedMB, maxMB);

        String payloadJson = Json.GSON.toJson(health);
        MessageEnvelope env = new MessageEnvelope(Protocol.TYPE_SERVER_HEALTH, payloadJson);
        Protocol.sign(env, cfg.secret);

        byte[] bytes = Json.GSON.toJson(env).getBytes(StandardCharsets.UTF_8);
        carrier.sendPluginMessage(this, CHANNEL, bytes);
    }

    public void reloadConfig() {
        cfg = ConfigIO.loadOrCreate(getDataFolder());
        messages = Messages.loadOrCreate(getDataFolder(), "messages/en_us.yml");
        placeholderFormats = PlaceholderFormats.loadOrCreate(getDataFolder());
    }

    private void broadcastStaffAlert(StaffAlert alert) {
        if (alert.alertType == null || messages == null) return;

        String msgKey = "staff_alerts." + alert.alertType;
        String raw = messages.get(msgKey);
        if (raw.equals(msgKey)) return; // no message configured

        // Replace placeholders in the message
        raw = raw.replace("{player}", alert.player != null ? alert.player : "?");
        raw = raw.replace("{server}", alert.server != null ? alert.server : "?");
        raw = raw.replace("{from}", alert.fromServer != null ? alert.fromServer : "?");
        raw = raw.replace("{to}", alert.server != null ? alert.server : "?");

        String formatted = ChatColor.translateAlternateColorCodes('&', raw);

        // Layered permissions: velocitools.staff.alerts covers all,
        // or velocitools.staff.alerts.<type> for specific alert types
        String specificPerm = "velocitools.staff.alerts." + alert.alertType;

        for (org.bukkit.entity.Player p : Bukkit.getOnlinePlayers()) {
            if (p.hasPermission("velocitools.staff.alerts") || p.hasPermission(specificPerm)) {
                p.sendMessage(formatted);
            }
        }
    }

    private void broadcastMessage(Broadcast bc) {
        if (bc.message == null || messages == null) return;

        String format = messages.get("broadcast.format");
        String raw = format.replace("{message}", bc.message)
                .replace("{sender}", bc.sender != null ? bc.sender : "Server");

        String formatted = ChatColor.translateAlternateColorCodes('&', raw);

        for (org.bukkit.entity.Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage(formatted);
        }
    }

    @Override
    public void onPluginMessageReceived(String channel, org.bukkit.entity.Player player, byte[] message) {
        getLogger().info("[Debug] Received plugin message on channel: " + channel + " (expected: " + CHANNEL + ")");

        if (!CHANNEL.equalsIgnoreCase(channel)) {
            getLogger().info("[Debug] Channel mismatch, ignoring");
            return;
        }
        if (cfg == null) {
            getLogger().warning("[Debug] Config is null!");
            return;
        }

        try {
            String json = new String(message, StandardCharsets.UTF_8);
            getLogger().info("[Debug] Message JSON (first 200 chars): " + json.substring(0, Math.min(200, json.length())));

            MessageEnvelope env = Json.GSON.fromJson(json, MessageEnvelope.class);
            if (env == null) {
                getLogger().warning("[Debug] Received null envelope");
                return;
            }

            getLogger().info("[Debug] Envelope type: " + env.type + ", ts: " + env.ts + ", sig present: " + (env.sig != null));

            boolean ok = Protocol.verify(env, cfg.secret, cfg.replayWindowSeconds);
            if (!ok) {
                getLogger().warning("[Debug] Message verification failed for type: " + env.type +
                    " (ts delta: " + (System.currentTimeMillis() - env.ts) + "ms, window: " + cfg.replayWindowSeconds + "s)");
                getLogger().warning("[Debug] Secret starts with: " + cfg.secret.substring(0, Math.min(8, cfg.secret.length())) + "...");
                return;
            }

            getLogger().info("[Debug] Received valid message type: " + env.type);

            if (Protocol.TYPE_SNAPSHOT_PUSH.equalsIgnoreCase(env.type)) {
                NetworkSnapshot snap = Json.GSON.fromJson(env.payloadJson, NetworkSnapshot.class);
                if (snap != null) cache.set(snap);
            } else if (Protocol.TYPE_STAFF_ALERT.equalsIgnoreCase(env.type)) {
                StaffAlert alert = Json.GSON.fromJson(env.payloadJson, StaffAlert.class);
                if (alert != null) broadcastStaffAlert(alert);
            } else if (Protocol.TYPE_BROADCAST.equalsIgnoreCase(env.type)) {
                Broadcast bc = Json.GSON.fromJson(env.payloadJson, Broadcast.class);
                if (bc != null) broadcastMessage(bc);
            } else if (Protocol.TYPE_STAFF_CHAT.equalsIgnoreCase(env.type)) {
                StaffChat sc = Json.GSON.fromJson(env.payloadJson, StaffChat.class);
                if (sc != null) {
                    getLogger().info("[StaffChat] " + sc.player + " (" + sc.server + "): " + sc.message);
                }
            }

        } catch (Exception ex) {
            getLogger().warning("Failed to process message: " + ex.getMessage());
        }
    }
}
