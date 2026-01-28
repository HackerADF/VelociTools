package dev.adf.VelociTools.velocity;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.connection.LoginEvent;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.event.player.ServerConnectedEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;

import com.velocitypowered.api.event.player.PlayerChatEvent;

import dev.adf.VelociTools.common.config.AnnouncementConfig;
import dev.adf.VelociTools.common.config.MessagingConfig;
import dev.adf.VelociTools.common.config.StaffChatConfig;
import dev.adf.VelociTools.common.messages.Messages;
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

import com.velocitypowered.api.command.CommandMeta;

import org.slf4j.Logger;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Plugin(id = "velocitools", name = "VelociTools", version = "1.0.0", authors = {"ADF"})
public class VelociToolsVelocity {
    private final Logger logger;
    private VelociToolsConfig cfg;
    private Messages messages;
    private MessagingConfig messagingConfig;
    private StaffChatConfig staffChatConfig;
    private MaintenanceManager maintenance;
    private WhitelistManager whitelist;
    private AnnouncementScheduler announcements;
    private StaffChatCommand staffChatCommand;

    public static final MinecraftChannelIdentifier CHANNEL =
            MinecraftChannelIdentifier.create("velocitools", "main");

    private final ProxyServer proxy;
    private final long startMs = System.currentTimeMillis();

    private File dataFolder;
    private final Map<UUID, Deque<String>> history = new ConcurrentHashMap<>();
    private final Map<String, ServerHealth> healthCache = new ConcurrentHashMap<>();
    private final Map<UUID, Long> joinTimes = new ConcurrentHashMap<>();
    private final Map<UUID, Long> serverJoinTimes = new ConcurrentHashMap<>();

    @Inject
    public VelociToolsVelocity(ProxyServer proxy, Logger logger) {
        this.proxy = proxy;
        this.logger = logger;
    }

    @Subscribe
    public void onInit(ProxyInitializeEvent e) {
        proxy.getChannelRegistrar().register(CHANNEL);
        logger.info("[Debug] Registered plugin message channel: {}", CHANNEL.getId());

        dataFolder = new File("plugins", "velocitools");
        cfg = ConfigIO.loadOrCreate(dataFolder);
        logger.info("[Debug] Secret starts with: {}...", cfg.secret.substring(0, Math.min(8, cfg.secret.length())));

        if (VelociToolsConfig.DEFAULT_SECRET.equals(cfg.secret)) {
            logger.warn("==============================================");
            logger.warn("VelociTools is using the DEFAULT SECRET!");
            logger.warn("Change 'secret' in plugins/velocitools/config.json");
            logger.warn("Use the SAME secret on proxy and all servers.");
            logger.warn("==============================================");
        }

        messages = Messages.loadOrCreate(dataFolder, "messages/en_us.yml");
        messagingConfig = MessagingConfig.loadOrCreate(dataFolder);
        staffChatConfig = StaffChatConfig.loadOrCreate(dataFolder);
        maintenance = new MaintenanceManager(dataFolder);
        whitelist = new WhitelistManager(dataFolder);

        AnnouncementConfig announcementConfig = AnnouncementConfig.loadOrCreate(dataFolder);
        announcements = new AnnouncementScheduler(this, announcementConfig);
        announcements.start();

        int interval = Math.max(1, cfg.pushIntervalSeconds);
        proxy.getScheduler().buildTask(this, () -> pushSnapshotToAllBackends())
                .repeat(interval, TimeUnit.SECONDS)
                .schedule();

        CommandMeta vtMeta = proxy.getCommandManager()
                .metaBuilder("vt")
                .aliases("velocitools")
                .plugin(this)
                .build();
        proxy.getCommandManager().register(vtMeta, new VelociToolsCommand(this));

        MsgCommand msgCommand = new MsgCommand(this);
        SocialSpyCommand socialSpyCommand = new SocialSpyCommand(this);
        msgCommand.setSocialSpy(socialSpyCommand);

        CommandMeta msgMeta = proxy.getCommandManager()
                .metaBuilder("msg")
                .aliases("tell", "pm")
                .plugin(this)
                .build();
        proxy.getCommandManager().register(msgMeta, msgCommand);

        CommandMeta replyMeta = proxy.getCommandManager()
                .metaBuilder("r")
                .aliases("reply")
                .plugin(this)
                .build();
        proxy.getCommandManager().register(replyMeta, new ReplyCommand(msgCommand));

        CommandMeta spyMeta = proxy.getCommandManager()
                .metaBuilder("socialspy")
                .plugin(this)
                .build();
        proxy.getCommandManager().register(spyMeta, socialSpyCommand);

        staffChatCommand = new StaffChatCommand(this);
        CommandMeta scMeta = proxy.getCommandManager()
                .metaBuilder("staffchat")
                .aliases("sc")
                .plugin(this)
                .build();
        proxy.getCommandManager().register(scMeta, staffChatCommand);

        // Staff chat toggle aliases
        StaffChatToggleCommand toggleCommand = new StaffChatToggleCommand(staffChatCommand, this);
        CommandMeta toggleMeta = proxy.getCommandManager()
                .metaBuilder("sctoggle")
                .aliases("staffchattoggle", "togglestaffchat")
                .plugin(this)
                .build();
        proxy.getCommandManager().register(toggleMeta, toggleCommand);

        // Staff list command
        StaffListCommand staffListCommand = new StaffListCommand(this);
        CommandMeta staffListMeta = proxy.getCommandManager()
                .metaBuilder("stafflist")
                .aliases("staff")
                .plugin(this)
                .build();
        proxy.getCommandManager().register(staffListMeta, staffListCommand);
    }

    @Subscribe
    public void onServerConnected(ServerConnectedEvent e) {
        UUID uuid = e.getPlayer().getUniqueId();
        String server = e.getServer().getServerInfo().getName();
        addHistory(uuid, "connect:" + server + "@" + Instant.now());

        // Track join time on first server connection
        joinTimes.putIfAbsent(uuid, System.currentTimeMillis());
        // Track server join time (reset on every server switch)
        serverJoinTimes.put(uuid, System.currentTimeMillis());

        if (cfg != null && cfg.staffAlerts) {
            Optional<com.velocitypowered.api.proxy.server.RegisteredServer> prev = e.getPreviousServer();
            StaffAlert alert;
            if (prev.isPresent()) {
                alert = StaffAlert.switchServer(
                        e.getPlayer().getUsername(),
                        prev.get().getServerInfo().getName(),
                        server);
            } else {
                alert = StaffAlert.join(e.getPlayer().getUsername(), server);
            }
            sendStaffAlert(alert);
        }
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent e) {
        UUID uuid = e.getPlayer().getUniqueId();
        addHistory(uuid, "disconnect@" + Instant.now());

        // Clean up join times
        joinTimes.remove(uuid);
        serverJoinTimes.remove(uuid);

        if (cfg != null && cfg.staffAlerts) {
            sendStaffAlert(StaffAlert.leave(e.getPlayer().getUsername()));
        }
    }

    @Subscribe
    public void onLogin(LoginEvent e) {
        if (maintenance == null || messages == null) return;
        if (!maintenance.isNetworkMaintenance()) return;
        if (e.getPlayer().hasPermission("velocitools.maintenance.bypass")) return;

        net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer legacy =
                net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacyAmpersand();
        String raw = messages.get("commands.maintenance.kick_network");
        e.setResult(LoginEvent.ComponentResult.denied(legacy.deserialize(raw)));
    }

    @Subscribe
    public void onServerPreConnect(ServerPreConnectEvent e) {
        if (messages == null || cfg == null) return;

        RegisteredServer target = e.getOriginalServer();
        String serverName = target.getServerInfo().getName();

        // Whitelist check
        if (whitelist != null && whitelist.isEnforced(serverName)
                && !e.getPlayer().hasPermission("velocitools.whitelist.bypass")
                && !whitelist.isAllowed(serverName, e.getPlayer().getUsername())) {

            net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer legacy =
                    net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacyAmpersand();

            if (e.getPlayer().getCurrentServer().isEmpty()) {
                e.setResult(ServerPreConnectEvent.ServerResult.denied());
                String msg = messages.get("commands.whitelist.denied", "server", serverName);
                e.getPlayer().disconnect(legacy.deserialize(msg));
            } else {
                e.setResult(ServerPreConnectEvent.ServerResult.denied());
                String msg = messages.get("commands.whitelist.denied", "server", serverName);
                e.getPlayer().sendMessage(legacy.deserialize(msg));
            }
            return;
        }

        // Maintenance check
        if (maintenance == null) return;
        if (!maintenance.isServerMaintenance(serverName)) return;
        if (e.getPlayer().hasPermission("velocitools.maintenance.bypass")) return;

        net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer legacy =
                net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacyAmpersand();

        // Try to redirect to fallback server
        String fallback = cfg.maintenanceFallbackServer;
        if (fallback != null && !fallback.isEmpty()) {
            Optional<RegisteredServer> fallbackServer = proxy.getServer(fallback);
            if (fallbackServer.isPresent() && !maintenance.isServerMaintenance(fallback)) {
                e.setResult(ServerPreConnectEvent.ServerResult.allowed(fallbackServer.get()));
                String msg = messages.get("commands.maintenance.kick_server",
                        "server", serverName, "fallback", fallbackServer.get().getServerInfo().getName());
                e.getPlayer().sendMessage(legacy.deserialize(msg));
                return;
            }
        }

        // No fallback — if player has no current server (initial join), disconnect them
        if (e.getPlayer().getCurrentServer().isEmpty()) {
            e.setResult(ServerPreConnectEvent.ServerResult.denied());
            String msg = messages.get("commands.maintenance.kick_server_no_fallback", "server", serverName);
            e.getPlayer().disconnect(legacy.deserialize(msg));
        } else {
            // Player is already connected somewhere — just deny the switch
            e.setResult(ServerPreConnectEvent.ServerResult.denied());
            String msg = messages.get("commands.maintenance.kick_server_no_fallback", "server", serverName);
            e.getPlayer().sendMessage(legacy.deserialize(msg));
        }
    }

    @Subscribe
    public void onPlayerChat(PlayerChatEvent e) {
        if (staffChatCommand == null || !staffChatCommand.isToggled(e.getPlayer().getUniqueId())) return;
        // Can't cancel signed chat messages in 1.19.1+, so just forward to staff chat as well
        // The message will appear in both regular chat AND staff chat
        sendStaffChat(e.getPlayer(), e.getMessage());
    }

    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        if (!CHANNEL.equals(event.getIdentifier())) return;
        if (cfg == null) return;

        // Only process messages from backend servers (ServerConnection), not from players
        if (!(event.getSource() instanceof ServerConnection conn)) return;
        event.setResult(PluginMessageEvent.ForwardResult.handled());

        try {
            String json = new String(event.getData(), StandardCharsets.UTF_8);
            MessageEnvelope env = Json.GSON.fromJson(json, MessageEnvelope.class);
            if (env == null) return;
            if (!Protocol.verify(env, cfg.secret, cfg.replayWindowSeconds)) return;

            if (Protocol.TYPE_SERVER_HEALTH.equalsIgnoreCase(env.type)) {
                ServerHealth health = Json.GSON.fromJson(env.payloadJson, ServerHealth.class);
                if (health != null) {
                    // Use the Velocity-known server name, not the one reported by Bukkit
                    String serverName = conn.getServerInfo().getName();
                    health.serverName = serverName;
                    healthCache.put(serverName, health);
                }
            }
        } catch (Exception ignored) {}
    }

    private void addHistory(UUID uuid, String entry) {
        history.computeIfAbsent(uuid, k -> new ArrayDeque<>()).addFirst(entry);
        Deque<String> dq = history.get(uuid);
        while (dq.size() > 50) dq.removeLast(); // cap
    }

    NetworkSnapshot buildSnapshot() {
        NetworkSnapshot snap = new NetworkSnapshot();
        snap.proxyUptimeMs = System.currentTimeMillis() - startMs;

        int global = proxy.getPlayerCount();
        snap.globalOnline = global;

        Map<String, Integer> serverCounts = new HashMap<>();
        Map<String, List<String>> serverPlayers = new HashMap<>();
        proxy.getAllServers().forEach(reg -> {
            String name = reg.getServerInfo().getName();
            List<String> players = new ArrayList<>();
            reg.getPlayersConnected().forEach(p -> players.add(p.getUsername()));
            serverCounts.put(name, players.size());
            serverPlayers.put(name, players);
        });
        snap.serverOnline = serverCounts;
        snap.serverPlayers = serverPlayers;
        snap.serverHealth = new HashMap<>(healthCache);

        // "staff" example: permission check
        List<String> staff = new ArrayList<>();
        proxy.getAllPlayers().forEach(p -> {
            if (p.hasPermission("velocitools.staff")) staff.add(p.getUsername());
        });
        snap.onlineStaff = staff;

        snap.generatedAt = System.currentTimeMillis();
        return snap;
    }

    private void pushSnapshotToAllBackends() {
        if (cfg == null) return;

        NetworkSnapshot snap = buildSnapshot();

        String payloadJson = Json.GSON.toJson(snap);

        MessageEnvelope env = new MessageEnvelope(Protocol.TYPE_SNAPSHOT_PUSH, payloadJson);
        Protocol.sign(env, cfg.secret);

        byte[] bytes = Json.GSON.toJson(env).getBytes(StandardCharsets.UTF_8);

        proxy.getAllPlayers().forEach(player -> player.sendPluginMessage(CHANNEL, bytes));
    }

    private void sendStaffAlert(StaffAlert alert) {
        if (cfg == null) return;

        String payloadJson = Json.GSON.toJson(alert);
        MessageEnvelope env = new MessageEnvelope(Protocol.TYPE_STAFF_ALERT, payloadJson);
        Protocol.sign(env, cfg.secret);

        byte[] bytes = Json.GSON.toJson(env).getBytes(StandardCharsets.UTF_8);
        proxy.getAllPlayers().forEach(player -> player.sendPluginMessage(CHANNEL, bytes));
    }

    void sendBroadcast(Broadcast broadcast) {
        if (cfg == null) return;

        String payloadJson = Json.GSON.toJson(broadcast);
        MessageEnvelope env = new MessageEnvelope(Protocol.TYPE_BROADCAST, payloadJson);
        Protocol.sign(env, cfg.secret);

        byte[] bytes = Json.GSON.toJson(env).getBytes(StandardCharsets.UTF_8);

        int playerCount = 0;
        if (broadcast.targetServer != null) {
            var serverOpt = proxy.getServer(broadcast.targetServer);
            if (serverOpt.isPresent()) {
                for (Player p : serverOpt.get().getPlayersConnected()) {
                    p.sendPluginMessage(CHANNEL, bytes);
                    playerCount++;
                }
            }
            logger.info("[Debug] Broadcast to server {} sent via {} players", broadcast.targetServer, playerCount);
        } else {
            for (Player p : proxy.getAllPlayers()) {
                p.sendPluginMessage(CHANNEL, bytes);
                playerCount++;
            }
            logger.info("[Debug] Broadcast to all servers sent via {} players", playerCount);
        }
    }

    void sendStaffChat(Player player, String message) {
        if (cfg == null || staffChatConfig == null || !staffChatConfig.enabled) return;

        String serverName = player.getCurrentServer()
                .map(c -> c.getServerInfo().getName()).orElse("unknown");

        String group = resolveGroup(player);

        StaffChat sc = new StaffChat(player.getUsername(), serverName, group, message);

        // Format and show on Velocity to all online staff
        String format = staffChatConfig.getFormat(group);
        String raw = format
                .replace("{player}", player.getUsername())
                .replace("{server}", serverName)
                .replace("{group}", group != null ? group : "default")
                .replace("{message}", message);

        net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer legacy =
                net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacyAmpersand();
        net.kyori.adventure.text.Component component = legacy.deserialize(raw);

        for (Player p : proxy.getAllPlayers()) {
            if (p.hasPermission("velocitools.staffchat")) {
                p.sendMessage(component);
            }
        }

        // Send to all backends for console / logging
        String payloadJson = Json.GSON.toJson(sc);
        MessageEnvelope env = new MessageEnvelope(Protocol.TYPE_STAFF_CHAT, payloadJson);
        Protocol.sign(env, cfg.secret);

        byte[] bytes = Json.GSON.toJson(env).getBytes(StandardCharsets.UTF_8);
        proxy.getAllPlayers().forEach(p -> p.sendPluginMessage(CHANNEL, bytes));
    }

    private String resolveGroup(Player player) {
        try {
            net.luckperms.api.LuckPerms lp = net.luckperms.api.LuckPermsProvider.get();
            net.luckperms.api.model.user.User user = lp.getUserManager().getUser(player.getUniqueId());
            if (user != null) {
                return user.getPrimaryGroup();
            }
        } catch (Exception ignored) {
            // LuckPerms not installed or not available
        }
        return null;
    }

    void reload() {
        cfg = ConfigIO.loadOrCreate(dataFolder);
        messages = Messages.loadOrCreate(dataFolder, "messages/en_us.yml");
        messagingConfig = MessagingConfig.loadOrCreate(dataFolder);
        staffChatConfig = StaffChatConfig.loadOrCreate(dataFolder);

        AnnouncementConfig announcementConfig = AnnouncementConfig.loadOrCreate(dataFolder);
        if (announcements != null) {
            announcements.reload(announcementConfig);
        }
    }

    Messages getMessages() {
        return messages;
    }

    MessagingConfig getMessagingConfig() {
        return messagingConfig;
    }

    StaffChatConfig getStaffChatConfig() {
        return staffChatConfig;
    }

    MaintenanceManager getMaintenance() {
        return maintenance;
    }

    WhitelistManager getWhitelist() {
        return whitelist;
    }

    ProxyServer getProxy() {
        return proxy;
    }

    Deque<String> getHistory(UUID uuid) {
        return history.get(uuid);
    }

    long getJoinTime(UUID uuid) {
        return joinTimes.getOrDefault(uuid, System.currentTimeMillis());
    }

    long getServerJoinTime(UUID uuid) {
        return serverJoinTimes.getOrDefault(uuid, System.currentTimeMillis());
    }

    UUID findUuidByName(String name) {
        for (Map.Entry<UUID, Deque<String>> entry : history.entrySet()) {
            Optional<com.velocitypowered.api.proxy.Player> player = proxy.getPlayer(entry.getKey());
            if (player.isPresent() && player.get().getUsername().equalsIgnoreCase(name)) {
                return entry.getKey();
            }
        }
        // Player may be offline — check all tracked UUIDs via proxy's cache
        return null;
    }

    String resolvePlayerGroup(Player player) {
        try {
            net.luckperms.api.LuckPerms lp = net.luckperms.api.LuckPermsProvider.get();
            net.luckperms.api.model.user.User user = lp.getUserManager().getUser(player.getUniqueId());
            if (user != null) {
                return user.getPrimaryGroup();
            }
        } catch (Exception ignored) {
            // LuckPerms not installed or not available
        }
        return "default";
    }
}
