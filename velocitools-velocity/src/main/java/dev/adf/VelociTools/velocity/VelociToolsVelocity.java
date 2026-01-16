package dev.adf.VelociTools.velocity;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.player.ServerConnectedEvent;
import com.velocitypowered.api.event.player.ServerPreConnectEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;

import dev.adf.VelociTools.common.model.NetworkSnapshot;
import dev.adf.VelociTools.common.util.Json;
import dev.adf.VelociTools.common.config.VelociToolsConfig;
import dev.adf.VelociTools.common.proto.MessageEnvelope;
import dev.adf.VelociTools.common.proto.Protocol;
import dev.adf.VelociTools.common.util.ConfigIO;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Plugin(id = "velocitools", name = "VelociTools", version = "1.0.0", authors = {"ADF"})
public class VelociToolsVelocity {
    private VelociToolsConfig cfg;

    public static final MinecraftChannelIdentifier CHANNEL =
            MinecraftChannelIdentifier.create("velocitools", "main");

    private final ProxyServer proxy;
    private final long startMs = System.currentTimeMillis();

    private final Map<UUID, Deque<String>> history = new ConcurrentHashMap<>();

    @Inject
    public VelociToolsVelocity(ProxyServer proxy) {
        this.proxy = proxy;
    }

    @Subscribe
    public void onInit(ProxyInitializeEvent e) {
        proxy.getChannelRegistrar().register(CHANNEL);

        File dataFolder = new File("plugins", "velocitools");
        cfg = ConfigIO.loadOrCreate(dataFolder);

        proxy.getScheduler().buildTask(this, () -> pushSnapshotToAllBackends())
                .repeat(2, TimeUnit.SECONDS)
                .schedule();
    }

    @Subscribe
    public void onPreConnect(ServerPreConnectEvent e) {
        // trakc intent
    }

    @Subscribe
    public void onServerConnected(ServerConnectedEvent e) {
        UUID uuid = e.getPlayer().getUniqueId();
        String server = e.getServer().getServerInfo().getName();
        addHistory(uuid, "connect:" + server + "@" + Instant.now());
    }

    @Subscribe
    public void onDisconnect(DisconnectEvent e) {
        UUID uuid = e.getPlayer().getUniqueId();
        addHistory(uuid, "disconnect@" + Instant.now());
    }

    private void addHistory(UUID uuid, String entry) {
        history.computeIfAbsent(uuid, k -> new ArrayDeque<>()).addFirst(entry);
        Deque<String> dq = history.get(uuid);
        while (dq.size() > 50) dq.removeLast(); // cap
    }

    private NetworkSnapshot buildSnapshot() {
        NetworkSnapshot snap = new NetworkSnapshot();
        snap.proxyUptimeMs = System.currentTimeMillis() - startMs;

        int global = proxy.getPlayerCount();
        snap.globalOnline = global;

        Map<String, Integer> serverCounts = new HashMap<>();
        proxy.getAllServers().forEach(reg -> {
            int count = reg.getPlayersConnected().size();
            serverCounts.put(reg.getServerInfo().getName(), count);
        });
        snap.serverOnline = serverCounts;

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

    // TODO: provide getters for history for commands
}
