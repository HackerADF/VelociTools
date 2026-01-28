package dev.adf.VelociTools.common.config;

import org.yaml.snakeyaml.Yaml;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AnnouncementConfig {
    public boolean enabled = true;
    public int intervalSeconds = 300;
    public String order = "sequential"; // "sequential" or "random"
    public List<Announcement> announcements = new ArrayList<>();

    public AnnouncementConfig() {
        announcements.add(new Announcement(
                "&8[&6Announcement&8] &fWelcome to the server! There are &e{online}&f players online.",
                List.of()));
        announcements.add(new Announcement(
                "&8[&6Announcement&8] &fJoin our Discord for updates and events!",
                List.of()));
        announcements.add(new Announcement(
                "&8[&6Announcement&8] &fCurrently running &e{servers}&f servers.",
                List.of()));
    }

    public static class Announcement {
        public String message;
        public List<String> servers; // empty = all servers

        public Announcement() {
            this.message = "";
            this.servers = List.of();
        }

        public Announcement(String message, List<String> servers) {
            this.message = message;
            this.servers = servers;
        }

        public boolean appliesToServer(String serverName) {
            if (servers == null || servers.isEmpty()) return true;
            return servers.stream().anyMatch(s -> s.equalsIgnoreCase(serverName));
        }
    }

    @SuppressWarnings("unchecked")
    public static AnnouncementConfig loadOrCreate(File dataFolder) {
        File dir = new File(dataFolder, "announcements");
        if (!dir.exists()) dir.mkdirs();

        File file = new File(dir, "config.yml");
        if (!file.exists()) {
            writeDefaults(file);
            return new AnnouncementConfig();
        }

        try (InputStream in = new FileInputStream(file)) {
            Yaml yaml = new Yaml();
            Map<String, Object> root = yaml.load(in);
            if (root == null) return new AnnouncementConfig();

            AnnouncementConfig cfg = new AnnouncementConfig();
            cfg.announcements.clear();

            if (root.containsKey("enabled")) cfg.enabled = (boolean) root.get("enabled");
            if (root.containsKey("interval_seconds"))
                cfg.intervalSeconds = ((Number) root.get("interval_seconds")).intValue();
            if (root.containsKey("order")) cfg.order = root.get("order").toString();

            List<Map<String, Object>> msgs = (List<Map<String, Object>>) root.get("announcements");
            if (msgs != null) {
                for (Map<String, Object> entry : msgs) {
                    String message = entry.getOrDefault("message", "").toString();
                    List<String> servers = new ArrayList<>();
                    Object serversObj = entry.get("servers");
                    if (serversObj instanceof List) {
                        for (Object s : (List<?>) serversObj) {
                            servers.add(s.toString());
                        }
                    }
                    cfg.announcements.add(new Announcement(message, servers));
                }
            }

            return cfg;
        } catch (Exception e) {
            return new AnnouncementConfig();
        }
    }

    private static void writeDefaults(File file) {
        String yaml = """
                # VelociTools Announcements Configuration
                enabled: true

                # Interval between announcements in seconds
                interval_seconds: 300

                # Order: "sequential" or "random"
                order: sequential

                # Announcement list
                # Placeholders: {online} = global player count, {servers} = server count
                # servers: [] means all servers; specify server names to restrict
                announcements:
                  - message: "&8[&6Announcement&8] &fWelcome to the server! There are &e{online}&f players online."
                    servers: []
                  - message: "&8[&6Announcement&8] &fJoin our Discord for updates and events!"
                    servers: []
                  - message: "&8[&6Announcement&8] &fCurrently running &e{servers}&f servers."
                    servers: []
                  # Example: only show on specific servers
                  # - message: "&8[&6Announcement&8] &fThis is a lobby-only announcement!"
                  #   servers:
                  #     - lobby
                  #     - hub
                """;
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(yaml.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {}
    }
}
