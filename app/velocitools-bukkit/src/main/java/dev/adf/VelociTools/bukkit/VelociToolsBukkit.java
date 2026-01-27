package dev.adf.VelociTools.bukkit;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;
import dev.adf.VelociTools.common.messages.Messages;
import dev.adf.VelociTools.common.messages.PlaceholderFormats;
import dev.adf.VelociTools.common.model.Broadcast;
import dev.adf.VelociTools.common.model.NetworkSnapshot;
import dev.adf.VelociTools.common.model.StaffAlert;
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

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new VelociToolsExpansion(this).register();
            getLogger().info("Registered PlaceholderAPI expansion: velocitools");
        } else {
            getLogger().warning("PlaceholderAPI not found; placeholders disabled.");
        }

        if ("CHANGE_ME_LONG_RANDOM_SECRET".equals(cfg.secret)) {
            getLogger().warning("VelociTools secret is default! Change plugins/VelociTools/config.json on ALL servers + proxy.");
        }

        VelociToolsCommandBukkit cmdHandler = new VelociToolsCommandBukkit(this);
        getCommand("vt").setExecutor(cmdHandler);
        getCommand("vt").setTabCompleter(cmdHandler);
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
        if (!CHANNEL.equalsIgnoreCase(channel)) return;
        if (cfg == null) return;

        try {
            String json = new String(message, StandardCharsets.UTF_8);
            MessageEnvelope env = Json.GSON.fromJson(json, MessageEnvelope.class);
            if (env == null) return;

            boolean ok = Protocol.verify(env, cfg.secret, cfg.replayWindowSeconds);
            if (!ok) return;

            if (Protocol.TYPE_SNAPSHOT_PUSH.equalsIgnoreCase(env.type)) {
                NetworkSnapshot snap = Json.GSON.fromJson(env.payloadJson, NetworkSnapshot.class);
                if (snap != null) cache.set(snap);
            } else if (Protocol.TYPE_STAFF_ALERT.equalsIgnoreCase(env.type)) {
                StaffAlert alert = Json.GSON.fromJson(env.payloadJson, StaffAlert.class);
                if (alert != null) broadcastStaffAlert(alert);
            } else if (Protocol.TYPE_BROADCAST.equalsIgnoreCase(env.type)) {
                Broadcast bc = Json.GSON.fromJson(env.payloadJson, Broadcast.class);
                if (bc != null) broadcastMessage(bc);
            }

        } catch (Exception ex) {
            getLogger().warning("Failed to process message: " + ex.getMessage());
        }
    }
}
