package dev.adf.VelociTools.velocity;

import com.google.gson.reflect.TypeToken;
import dev.adf.VelociTools.common.util.Json;

import java.io.*;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class WhitelistManager {

    private final Map<String, ServerWhitelist> whitelists = new ConcurrentHashMap<>();
    private final File stateFile;

    public WhitelistManager(File dataFolder) {
        this.stateFile = new File(dataFolder, "whitelists.json");
        load();
    }

    public boolean isEnforced(String serverName) {
        ServerWhitelist wl = whitelists.get(serverName.toLowerCase());
        return wl != null && wl.enabled;
    }

    public boolean isAllowed(String serverName, String playerName) {
        ServerWhitelist wl = whitelists.get(serverName.toLowerCase());
        if (wl == null || !wl.enabled) return true;
        return wl.players.stream().anyMatch(p -> p.equalsIgnoreCase(playerName));
    }

    public boolean toggleEnforcement(String serverName) {
        ServerWhitelist wl = whitelists.computeIfAbsent(
                serverName.toLowerCase(), k -> new ServerWhitelist());
        wl.enabled = !wl.enabled;
        save();
        return wl.enabled;
    }

    public boolean addPlayer(String serverName, String playerName) {
        ServerWhitelist wl = whitelists.computeIfAbsent(
                serverName.toLowerCase(), k -> new ServerWhitelist());
        boolean added = wl.players.add(playerName.toLowerCase());
        if (added) save();
        return added;
    }

    public boolean removePlayer(String serverName, String playerName) {
        ServerWhitelist wl = whitelists.get(serverName.toLowerCase());
        if (wl == null) return false;
        boolean removed = wl.players.remove(playerName.toLowerCase());
        if (removed) save();
        return removed;
    }

    public Set<String> getPlayers(String serverName) {
        ServerWhitelist wl = whitelists.get(serverName.toLowerCase());
        if (wl == null) return Collections.emptySet();
        return Collections.unmodifiableSet(wl.players);
    }

    private void load() {
        if (!stateFile.exists()) return;

        try (Reader reader = new InputStreamReader(new FileInputStream(stateFile), StandardCharsets.UTF_8)) {
            Type type = new TypeToken<Map<String, ServerWhitelist>>() {}.getType();
            Map<String, ServerWhitelist> loaded = Json.GSON.fromJson(reader, type);
            if (loaded != null) {
                whitelists.putAll(loaded);
            }
        } catch (Exception ignored) {}
    }

    private void save() {
        stateFile.getParentFile().mkdirs();

        try (Writer writer = new OutputStreamWriter(new FileOutputStream(stateFile), StandardCharsets.UTF_8)) {
            Json.GSON.toJson(whitelists, writer);
        } catch (Exception e) {
            System.err.println("[VelociTools] Failed to save whitelist state: " + e.getMessage());
        }
    }

    private static class ServerWhitelist {
        boolean enabled = false;
        Set<String> players = new LinkedHashSet<>();
    }
}
