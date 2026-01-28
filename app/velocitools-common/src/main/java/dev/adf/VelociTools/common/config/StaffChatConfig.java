package dev.adf.VelociTools.common.config;

import org.yaml.snakeyaml.Yaml;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class StaffChatConfig {
    public boolean enabled = true;
    public String defaultFormat = "&8[&bSC&8] &7{player} &8(&7{server}&8): &f{message}";
    public Map<String, String> groupFormats = new LinkedHashMap<>();
    public List<String> groupOrder = new ArrayList<>();
    public Map<String, String> staffListGroupFormats = new LinkedHashMap<>();
    public String defaultStaffListGroupFormat = "&7{group} &8({count})";

    public StaffChatConfig() {
        groupFormats.put("owner", "&8[&bSC&8] &4[Owner] &f{player} &8(&7{server}&8): &f{message}");
        groupFormats.put("admin", "&8[&bSC&8] &c[Admin] &f{player} &8(&7{server}&8): &f{message}");
        groupFormats.put("mod", "&8[&bSC&8] &e[Mod] &f{player} &8(&7{server}&8): &f{message}");
        groupFormats.put("helper", "&8[&bSC&8] &a[Helper] &f{player} &8(&7{server}&8): &f{message}");

        groupOrder.add("owner");
        groupOrder.add("admin");
        groupOrder.add("mod");
        groupOrder.add("helper");

        staffListGroupFormats.put("owner", "&4[Owner] &8({count})");
        staffListGroupFormats.put("admin", "&c[Admin] &8({count})");
        staffListGroupFormats.put("mod", "&e[Mod] &8({count})");
        staffListGroupFormats.put("helper", "&a[Helper] &8({count})");
    }

    public String getFormat(String group) {
        if (group != null && groupFormats.containsKey(group.toLowerCase())) {
            return groupFormats.get(group.toLowerCase());
        }
        return defaultFormat;
    }

    public List<String> getGroupOrder() {
        return groupOrder;
    }

    public String getStaffListGroupFormat(String group) {
        if (group != null && staffListGroupFormats.containsKey(group.toLowerCase())) {
            return staffListGroupFormats.get(group.toLowerCase());
        }
        return defaultStaffListGroupFormat.replace("{group}", group != null ? group : "default");
    }

    @SuppressWarnings("unchecked")
    public static StaffChatConfig loadOrCreate(File dataFolder) {
        File dir = new File(dataFolder, "staffchat");
        if (!dir.exists()) dir.mkdirs();

        File file = new File(dir, "config.yml");
        if (!file.exists()) {
            writeDefaults(file);
            return new StaffChatConfig();
        }

        try (InputStream in = new FileInputStream(file)) {
            Yaml yaml = new Yaml();
            Map<String, Object> root = yaml.load(in);
            if (root == null) return new StaffChatConfig();

            StaffChatConfig cfg = new StaffChatConfig();
            if (root.containsKey("enabled")) cfg.enabled = (boolean) root.get("enabled");
            if (root.containsKey("default_format")) cfg.defaultFormat = root.get("default_format").toString();

            Map<String, Object> groups = (Map<String, Object>) root.get("group_formats");
            if (groups != null) {
                cfg.groupFormats.clear();
                for (Map.Entry<String, Object> entry : groups.entrySet()) {
                    cfg.groupFormats.put(entry.getKey().toLowerCase(), entry.getValue().toString());
                }
            }

            List<String> order = (List<String>) root.get("group_order");
            if (order != null) {
                cfg.groupOrder.clear();
                cfg.groupOrder.addAll(order);
            }

            if (root.containsKey("stafflist_default_format")) {
                cfg.defaultStaffListGroupFormat = root.get("stafflist_default_format").toString();
            }

            Map<String, Object> staffListFormats = (Map<String, Object>) root.get("stafflist_group_formats");
            if (staffListFormats != null) {
                cfg.staffListGroupFormats.clear();
                for (Map.Entry<String, Object> entry : staffListFormats.entrySet()) {
                    cfg.staffListGroupFormats.put(entry.getKey().toLowerCase(), entry.getValue().toString());
                }
            }

            return cfg;
        } catch (Exception e) {
            return new StaffChatConfig();
        }
    }

    private static void writeDefaults(File file) {
        String yaml = """
                # VelociTools Staff Chat Configuration
                enabled: true

                # Default format when no group format matches
                # Placeholders: {player}, {server}, {group}, {message}
                default_format: "&8[&bSC&8] &7{player} &8(&7{server}&8): &f{message}"

                # Per LuckPerms group formats (matched by primary group)
                # Group names are case-insensitive
                group_formats:
                  owner: "&8[&bSC&8] &4[Owner] &f{player} &8(&7{server}&8): &f{message}"
                  admin: "&8[&bSC&8] &c[Admin] &f{player} &8(&7{server}&8): &f{message}"
                  mod: "&8[&bSC&8] &e[Mod] &f{player} &8(&7{server}&8): &f{message}"
                  helper: "&8[&bSC&8] &a[Helper] &f{player} &8(&7{server}&8): &f{message}"

                # Order groups appear in /stafflist (top to bottom)
                group_order:
                  - owner
                  - admin
                  - mod
                  - helper

                # /stafflist group header formats
                # Placeholders: {group}, {count}
                stafflist_default_format: "&7{group} &8({count})"
                stafflist_group_formats:
                  owner: "&4[Owner] &8({count})"
                  admin: "&c[Admin] &8({count})"
                  mod: "&e[Mod] &8({count})"
                  helper: "&a[Helper] &8({count})"
                """;
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(yaml.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {}
    }
}
