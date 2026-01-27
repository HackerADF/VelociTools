package dev.adf.VelociTools.common.config;

import org.yaml.snakeyaml.Yaml;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

public class MessagingConfig {
    public boolean enabled = true;

    // Formats
    public String senderFormat = "&8[&dYou &7-> &d{recipient}&8] &f{message}";
    public String recipientFormat = "&8[&d{sender} &7-> &dYou&8] &f{message}";

    // Hover on sender name
    public boolean hoverSenderEnabled = true;
    public List<String> hoverSenderText = List.of(
            "&7Player: &f{player}",
            "&7Server: &f{server}",
            "&7Click to reply"
    );

    // Hover on message body (click to copy)
    public boolean hoverMessageEnabled = true;
    public List<String> hoverMessageText = List.of("&7Click to copy message");
    public String messageClickAction = "COPY_TO_CLIPBOARD";

    // Sound
    public boolean soundEnabled = true;
    public String soundType = "minecraft:entity.experience_orb.pickup";
    public float soundVolume = 1.0f;
    public float soundPitch = 1.0f;

    public MessagingConfig() {}

    @SuppressWarnings("unchecked")
    public static MessagingConfig loadOrCreate(File dataFolder) {
        File dir = new File(dataFolder, "messaging");
        if (!dir.exists()) dir.mkdirs();

        File file = new File(dir, "config.yml");
        if (!file.exists()) {
            writeDefaults(file);
            return new MessagingConfig();
        }

        try (InputStream in = new FileInputStream(file)) {
            Yaml yaml = new Yaml();
            Map<String, Object> root = yaml.load(in);
            if (root == null) return new MessagingConfig();

            MessagingConfig cfg = new MessagingConfig();
            if (root.containsKey("enabled")) cfg.enabled = (boolean) root.get("enabled");

            Map<String, Object> formats = (Map<String, Object>) root.get("formats");
            if (formats != null) {
                if (formats.containsKey("sender")) cfg.senderFormat = formats.get("sender").toString();
                if (formats.containsKey("recipient")) cfg.recipientFormat = formats.get("recipient").toString();
            }

            Map<String, Object> hover = (Map<String, Object>) root.get("hover");
            if (hover != null) {
                Map<String, Object> senderHover = (Map<String, Object>) hover.get("sender_name");
                if (senderHover != null) {
                    if (senderHover.containsKey("enabled"))
                        cfg.hoverSenderEnabled = (boolean) senderHover.get("enabled");
                    if (senderHover.containsKey("text") && senderHover.get("text") instanceof List)
                        cfg.hoverSenderText = ((List<?>) senderHover.get("text")).stream()
                                .map(Object::toString).toList();
                }
                Map<String, Object> msgHover = (Map<String, Object>) hover.get("message");
                if (msgHover != null) {
                    if (msgHover.containsKey("enabled"))
                        cfg.hoverMessageEnabled = (boolean) msgHover.get("enabled");
                    if (msgHover.containsKey("text") && msgHover.get("text") instanceof List)
                        cfg.hoverMessageText = ((List<?>) msgHover.get("text")).stream()
                                .map(Object::toString).toList();
                    if (msgHover.containsKey("click_action"))
                        cfg.messageClickAction = msgHover.get("click_action").toString();
                }
            }

            Map<String, Object> sound = (Map<String, Object>) root.get("sound");
            if (sound != null) {
                if (sound.containsKey("enabled")) cfg.soundEnabled = (boolean) sound.get("enabled");
                if (sound.containsKey("type")) cfg.soundType = sound.get("type").toString();
                if (sound.containsKey("volume")) cfg.soundVolume = ((Number) sound.get("volume")).floatValue();
                if (sound.containsKey("pitch")) cfg.soundPitch = ((Number) sound.get("pitch")).floatValue();
            }

            return cfg;
        } catch (Exception e) {
            return new MessagingConfig();
        }
    }

    private static void writeDefaults(File file) {
        String yaml = """
                # VelociTools Messaging Configuration
                enabled: true

                formats:
                  # {sender} = sender name, {recipient} = recipient name, {message} = message text
                  sender: "&8[&dYou &7-> &d{recipient}&8] &f{message}"
                  recipient: "&8[&d{sender} &7-> &dYou&8] &f{message}"

                hover:
                  sender_name:
                    enabled: true
                    text:
                      - "&7Player: &f{player}"
                      - "&7Server: &f{server}"
                      - "&7Click to reply"
                  message:
                    enabled: true
                    text:
                      - "&7Click to copy message"
                    # COPY_TO_CLIPBOARD or SUGGEST_COMMAND
                    click_action: COPY_TO_CLIPBOARD

                sound:
                  enabled: true
                  # Minecraft sound ID
                  type: "minecraft:entity.experience_orb.pickup"
                  volume: 1.0
                  pitch: 1.0
                """;
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(yaml.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {}
    }
}
