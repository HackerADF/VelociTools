package dev.adf.VelociTools.common.messages;

import org.yaml.snakeyaml.Yaml;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Configurable placeholder display formats with default, null, and conditional values.
 *
 * <p>Each placeholder in format.yml has:
 * <ul>
 *   <li><b>default</b>: format string using {value} (e.g., "{value} players")</li>
 *   <li><b>null</b>: value when no data is available</li>
 *   <li><b>conditions</b>: map of exact value -> override format (e.g., "0" -> "No players")</li>
 * </ul>
 */
public final class PlaceholderFormats {

    private final Map<String, FormatEntry> formats = new LinkedHashMap<>();

    public static class FormatEntry {
        public String defaultFormat = "{value}";
        public String nullValue = "";
        public Map<String, String> conditions = new LinkedHashMap<>();
    }

    private PlaceholderFormats() {}

    public static PlaceholderFormats loadOrCreate(File dataFolder) {
        File dir = new File(dataFolder, "placeholders");
        if (!dir.exists()) dir.mkdirs();

        File file = new File(dir, "format.yml");
        if (!file.exists()) {
            writeDefaults(file);
        }

        PlaceholderFormats pf = new PlaceholderFormats();
        try (InputStream in = new FileInputStream(file)) {
            Yaml yaml = new Yaml();
            Map<String, Object> root = yaml.load(in);
            if (root != null) {
                parseFormats(root, pf.formats);
            }
        } catch (Exception e) {
            writeDefaults(file);
            pf.formats.clear();
            parseFromString(pf, defaultYaml());
        }
        return pf;
    }

    /**
     * Format a placeholder value.
     *
     * @param placeholderId the placeholder key (e.g., "global_online")
     * @param rawValue      the raw value, or null if no data
     * @return formatted string
     */
    public String format(String placeholderId, String rawValue) {
        FormatEntry entry = formats.get(placeholderId);
        if (entry == null) {
            return rawValue != null ? rawValue : "";
        }

        if (rawValue == null) {
            return entry.nullValue;
        }

        // Check conditions (exact match on raw value)
        String conditional = entry.conditions.get(rawValue);
        if (conditional != null) {
            return conditional.replace("{value}", rawValue);
        }

        return entry.defaultFormat.replace("{value}", rawValue);
    }

    @SuppressWarnings("unchecked")
    private static void parseFormats(Map<String, Object> root, Map<String, FormatEntry> out) {
        for (Map.Entry<String, Object> top : root.entrySet()) {
            if (!(top.getValue() instanceof Map)) continue;
            Map<String, Object> block = (Map<String, Object>) top.getValue();

            FormatEntry fe = new FormatEntry();
            if (block.containsKey("default")) fe.defaultFormat = block.get("default").toString();
            if (block.containsKey("null")) fe.nullValue = block.get("null").toString();
            if (block.containsKey("conditions") && block.get("conditions") instanceof Map) {
                Map<String, Object> conds = (Map<String, Object>) block.get("conditions");
                for (Map.Entry<String, Object> c : conds.entrySet()) {
                    fe.conditions.put(c.getKey(), c.getValue().toString());
                }
            }
            out.put(top.getKey(), fe);
        }
    }

    private static void parseFromString(PlaceholderFormats pf, String yaml) {
        try {
            Yaml y = new Yaml();
            Map<String, Object> root = y.load(yaml);
            if (root != null) parseFormats(root, pf.formats);
        } catch (Exception ignored) {}
    }

    private static void writeDefaults(File file) {
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(defaultYaml().getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {}
    }

    private static String defaultYaml() {
        return """
                global_online:
                  default: "{value}"
                  "null": "0"
                  conditions:
                    "0": "0"

                server_online:
                  default: "{value}"
                  "null": "0"

                staff_online:
                  default: "{value}"
                  "null": "0"

                proxy_uptime:
                  default: "{value}"
                  "null": "0s"

                server_players:
                  default: "{value}"
                  "null": ""

                staff_list:
                  default: "{value}"
                  "null": ""

                server_tps:
                  default: "{value}"
                  "null": "?"

                server_memory:
                  default: "{value}"
                  "null": "?"
                """;
    }
}
