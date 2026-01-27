package dev.adf.VelociTools.velocity;

import com.google.gson.reflect.TypeToken;
import dev.adf.VelociTools.common.util.Json;

import java.io.*;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class MaintenanceManager {

    private boolean networkMaintenance = false;
    private final Set<String> serverMaintenance = ConcurrentHashMap.newKeySet();
    private final File stateFile;

    public MaintenanceManager(File dataFolder) {
        this.stateFile = new File(dataFolder, "maintenance.json");
        load();
    }

    public boolean isNetworkMaintenance() {
        return networkMaintenance;
    }

    public boolean isServerMaintenance(String serverName) {
        return serverMaintenance.contains(serverName.toLowerCase());
    }

    public boolean toggleNetwork() {
        networkMaintenance = !networkMaintenance;
        save();
        return networkMaintenance;
    }

    public boolean toggleServer(String serverName) {
        String key = serverName.toLowerCase();
        if (serverMaintenance.contains(key)) {
            serverMaintenance.remove(key);
            save();
            return false;
        } else {
            serverMaintenance.add(key);
            save();
            return true;
        }
    }

    public Set<String> getServersInMaintenance() {
        return Collections.unmodifiableSet(serverMaintenance);
    }

    private void load() {
        if (!stateFile.exists()) return;

        try (Reader reader = new InputStreamReader(new FileInputStream(stateFile), StandardCharsets.UTF_8)) {
            Type type = new TypeToken<MaintenanceState>() {}.getType();
            MaintenanceState state = Json.GSON.fromJson(reader, type);
            if (state != null) {
                networkMaintenance = state.network;
                if (state.servers != null) {
                    serverMaintenance.addAll(state.servers);
                }
            }
        } catch (Exception ignored) {}
    }

    private void save() {
        stateFile.getParentFile().mkdirs();

        MaintenanceState state = new MaintenanceState();
        state.network = networkMaintenance;
        state.servers = Set.copyOf(serverMaintenance);

        try (Writer writer = new OutputStreamWriter(new FileOutputStream(stateFile), StandardCharsets.UTF_8)) {
            Json.GSON.toJson(state, writer);
        } catch (Exception e) {
            System.err.println("[VelociTools] Failed to save maintenance state: " + e.getMessage());
        }
    }

    private static class MaintenanceState {
        boolean network;
        Set<String> servers;
    }
}
