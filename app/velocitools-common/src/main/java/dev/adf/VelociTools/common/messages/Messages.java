package dev.adf.VelociTools.common.messages;

import org.yaml.snakeyaml.Yaml;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Loads messages from a YAML file with dot-notation access and {placeholder} substitution.
 * Supports &amp; color codes (translation is left to platform-specific code).
 */
public final class Messages {

    private final Map<String, String> entries = new LinkedHashMap<>();

    private Messages() {}

    public static Messages loadOrCreate(File dataFolder, String resourcePath) {
        File dir = new File(dataFolder, "messages");
        if (!dir.exists()) dir.mkdirs();

        File file = new File(dir, "en_us.yml");
        if (!file.exists()) {
            writeDefaults(file);
        }

        Messages m = new Messages();
        try (InputStream in = new FileInputStream(file)) {
            Yaml yaml = new Yaml();
            Map<String, Object> root = yaml.load(in);
            if (root != null) {
                flatten("", root, m.entries);
            }
        } catch (Exception e) {
            // Fall back to defaults
            writeDefaults(file);
            m.entries.clear();
            loadFromString(m, defaultYaml());
        }
        return m;
    }

    public String get(String key) {
        return entries.getOrDefault(key, key);
    }

    public String get(String key, String... replacements) {
        String msg = get(key);
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            msg = msg.replace("{" + replacements[i] + "}", replacements[i + 1]);
        }
        return msg;
    }

    @SuppressWarnings("unchecked")
    private static void flatten(String prefix, Map<String, Object> map, Map<String, String> out) {
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            String key = prefix.isEmpty() ? entry.getKey() : prefix + "." + entry.getKey();
            Object val = entry.getValue();
            if (val instanceof Map) {
                flatten(key, (Map<String, Object>) val, out);
            } else if (val != null) {
                out.put(key, val.toString());
            }
        }
    }

    private static void loadFromString(Messages m, String yaml) {
        try {
            Yaml y = new Yaml();
            Map<String, Object> root = y.load(yaml);
            if (root != null) flatten("", root, m.entries);
        } catch (Exception ignored) {}
    }

    private static void writeDefaults(File file) {
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(defaultYaml().getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {}
    }

    private static String defaultYaml() {
        return """
                staff_alerts:
                  join: "&a+ &f{player} &7joined the network &8({server})"
                  leave: "&c- &f{player} &7left the network"
                  switch: "&e~ &f{player} &7switched &f{from} &7-> &f{to}"

                commands:
                  no_permission: "&cNo permission."
                  no_data: "&cNo network data available yet."
                  usage_header: "&6&lVelociTools Commands"
                  status:
                    header: "&6&lNetwork Status"
                    online: "&7 Online: &f{value}"
                    servers: "&7 Servers: &f{value}"
                    staff: "&7 Staff: &f{value}"
                    staff_names: " &8({names})"
                    uptime: "&7 Uptime: &f{value}"
                  servers:
                    header: "&6&lServer List"
                    entry: "&e {name}&8 - &f{count}"
                    total: "&7 Total: {value}"
                  find:
                    found: "&f{player} &7is on &e{server}"
                    not_found: "&cPlayer '{player}' is not online."
                  history:
                    header: "&6&lHistory for {player} &8({count} entries)"
                    connect: " &a+ &f{server} &8{time}"
                    disconnect: " &c- &fdisconnected &8{time}"
                    more: " &8... and {count} more"
                    no_history: "&cNo history found for '{player}'."
                    usage: "&cUsage: /vt history <player>"
                  send:
                    success: "&aSent &f{player}&a to &f{server}&a."
                    player_not_found: "&cPlayer '{player}' is not online."
                    server_not_found: "&cServer '{server}' not found."
                    already_on: "&c{player} is already on {server}."
                    usage: "&cUsage: /vt send <player> <server>"
                  sendall:
                    success: "&aSent &f{count}&a players from &f{from}&a to &f{to}&a."
                    server_not_found: "&cServer '{server}' not found."
                    same_server: "&cSource and destination servers cannot be the same."
                    no_players: "&cNo players on {server}."
                    usage: "&cUsage: /vt sendall <from> <to>"
                  broadcast:
                    sent: "&aBroadcast sent to all servers."
                    sent_server: "&aBroadcast sent to &f{server}&a."
                    usage: "&cUsage: /vt broadcast [-s <server>] <message>"
                  kick:
                    success: "&aKicked &f{player}&a from the network."
                    not_found: "&cPlayer '{player}' is not online."
                    usage: "&cUsage: /vt kick <player> [reason]"
                    default_reason: "Kicked by an administrator."
                    screen: "&cYou have been kicked.\\n\\n&f{reason}"
                  list:
                    header: "&6&lOnline Players &8({total})"
                    server: " &e{name} &8({count}): &f{players}"
                    empty_server: " &e{name} &8(0)"
                    no_players: "&7No players online."
                  whitelist:
                    enabled: "&aWhitelist &aenabled&a for &f{server}&a."
                    disabled: "&aWhitelist &cdisabled&a for &f{server}&a."
                    added: "&aAdded &f{player}&a to &f{server}&a whitelist."
                    already_added: "&c{player} is already on the whitelist for {server}."
                    removed: "&aRemoved &f{player}&a from &f{server}&a whitelist."
                    not_found: "&c{player} is not on the whitelist for {server}."
                    server_not_found: "&cServer '{server}' not found."
                    denied: "&cYou are not whitelisted on {server}."
                    list_header: "&6&lWhitelist for {server} &8({state}&8)"
                    list_empty: "&7 No players whitelisted."
                    list_entries: "&7 Players: &f{players}"
                    usage: "&cUsage: /vt whitelist <server> <on|off|add|remove|list>"
                    usage_add: "&cUsage: /vt whitelist <server> add <player>"
                    usage_remove: "&cUsage: /vt whitelist <server> remove <player>"
                  maintenance:
                    network_enabled: "&cNetwork maintenance mode &aenabled&c. Non-staff players will be kicked."
                    network_disabled: "&aNetwork maintenance mode &cdisabled&a."
                    server_enabled: "&cMaintenance mode &aenabled&c for &f{server}&c."
                    server_disabled: "&aMaintenance mode &cdisabled&a for &f{server}&a."
                    server_not_found: "&cServer '{server}' not found."
                    usage: "&cUsage: /vt maintenance [server|status]"
                    status_header: "&6&lMaintenance Status"
                    status_network: "&7 Network: {state}"
                    status_servers: "&7 Servers: &f{list}"
                    status_none: "&7 No servers in maintenance."
                    kick_network: "&c&lServer Maintenance\\n\\n&fThe network is currently under maintenance.\\n&7Please try again later."
                    kick_server: "&c&lServer Maintenance\\n\\n&f{server} is currently under maintenance.\\n&7You have been moved to {fallback}."
                    kick_server_no_fallback: "&c&lServer Maintenance\\n\\n&f{server} is currently under maintenance.\\n&7No fallback server available."

                broadcast:
                  format: "&8[&6Broadcast&8] &f{message}"

                socialspy:
                  format: "&8[&dSPY&8] &d{sender} &7-> &d{recipient}&8: &f{message}"
                  enabled: "&aSocial spy enabled."
                  disabled: "&cSocial spy disabled."

                staffchat:
                  toggle_on: "&aStaff chat relay enabled. Your messages will also appear in staff chat."
                  toggle_off: "&cStaff chat relay disabled. Use /sc <message> for staff-only chat."

                stafflist:
                  header: "&6&lOnline Staff &8({count})"
                  entry: "  &f{player} &8- &7{server} &8(&7{time}&8)"
                  empty: "&7No staff members online."
                """;
    }
}
