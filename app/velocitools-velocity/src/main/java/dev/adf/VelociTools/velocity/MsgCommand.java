package dev.adf.VelociTools.velocity;

import com.velocitypowered.api.command.SimpleCommand;
import com.velocitypowered.api.proxy.Player;
import dev.adf.VelociTools.common.config.MessagingConfig;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import dev.adf.VelociTools.common.messages.Messages;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class MsgCommand implements SimpleCommand {

    private final VelociToolsVelocity plugin;
    private final Map<UUID, UUID> lastMessageSender = new ConcurrentHashMap<>();
    private SocialSpyCommand socialSpy;

    public MsgCommand(VelociToolsVelocity plugin) {
        this.plugin = plugin;
    }

    void setSocialSpy(SocialSpyCommand socialSpy) {
        this.socialSpy = socialSpy;
    }

    @Override
    public void execute(Invocation invocation) {
        if (!(invocation.source() instanceof Player sender)) {
            invocation.source().sendMessage(
                    Component.text("Only players can use this command.", NamedTextColor.RED));
            return;
        }

        MessagingConfig cfg = plugin.getMessagingConfig();
        if (cfg == null || !cfg.enabled) {
            sender.sendMessage(Component.text("Messaging is disabled.", NamedTextColor.RED));
            return;
        }

        String[] args = invocation.arguments();
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /msg <player> <message>", NamedTextColor.RED));
            return;
        }

        String targetName = args[0];
        String message = String.join(" ", Arrays.copyOfRange(args, 1, args.length));

        Optional<Player> targetOpt = plugin.getProxy().getPlayer(targetName);
        if (targetOpt.isEmpty()) {
            sender.sendMessage(Component.text("Player '" + targetName + "' is not online.", NamedTextColor.RED));
            return;
        }

        Player target = targetOpt.get();
        if (target.getUniqueId().equals(sender.getUniqueId())) {
            sender.sendMessage(Component.text("You cannot message yourself.", NamedTextColor.RED));
            return;
        }

        sendMessage(sender, target, message, cfg);
    }

    public void sendReply(Player sender, String message) {
        MessagingConfig cfg = plugin.getMessagingConfig();
        if (cfg == null || !cfg.enabled) {
            sender.sendMessage(Component.text("Messaging is disabled.", NamedTextColor.RED));
            return;
        }

        UUID lastId = lastMessageSender.get(sender.getUniqueId());
        if (lastId == null) {
            sender.sendMessage(Component.text("No one to reply to.", NamedTextColor.RED));
            return;
        }

        Optional<Player> targetOpt = plugin.getProxy().getPlayer(lastId);
        if (targetOpt.isEmpty()) {
            sender.sendMessage(Component.text("That player is no longer online.", NamedTextColor.RED));
            return;
        }

        sendMessage(sender, targetOpt.get(), message, cfg);
    }

    private void sendMessage(Player sender, Player target, String message, MessagingConfig cfg) {
        LegacyComponentSerializer legacy = LegacyComponentSerializer.legacyAmpersand();

        // Track for /r
        lastMessageSender.put(target.getUniqueId(), sender.getUniqueId());
        lastMessageSender.put(sender.getUniqueId(), target.getUniqueId());

        // Build sender view
        String senderRaw = cfg.senderFormat
                .replace("{recipient}", target.getUsername())
                .replace("{sender}", sender.getUsername())
                .replace("{message}", message);
        sender.sendMessage(buildComponent(senderRaw, sender, target, message, cfg, legacy));

        // Build recipient view
        String recipientRaw = cfg.recipientFormat
                .replace("{sender}", sender.getUsername())
                .replace("{recipient}", target.getUsername())
                .replace("{message}", message);
        target.sendMessage(buildComponent(recipientRaw, sender, target, message, cfg, legacy));

        // Play sound to recipient
        if (cfg.soundEnabled) {
            try {
                target.playSound(Sound.sound(
                        Key.key(cfg.soundType),
                        Sound.Source.MASTER,
                        cfg.soundVolume,
                        cfg.soundPitch
                ));
            } catch (Exception ignored) {}
        }

        // Social spy notification
        if (socialSpy != null) {
            Messages msgs = plugin.getMessages();
            String spyRaw = msgs.get("socialspy.format",
                    "sender", sender.getUsername(),
                    "recipient", target.getUsername(),
                    "message", message);
            Component spyComponent = legacy.deserialize(spyRaw);

            for (UUID spyId : socialSpy.getSpyingPlayers()) {
                if (spyId.equals(sender.getUniqueId()) || spyId.equals(target.getUniqueId())) continue;
                plugin.getProxy().getPlayer(spyId).ifPresent(spy -> {
                    if (!sender.hasPermission("velocitools.socialspy.exempt")
                            && !target.hasPermission("velocitools.socialspy.exempt")) {
                        spy.sendMessage(spyComponent);
                    }
                });
            }
        }
    }

    private Component buildComponent(String rawFormat, Player sender, Player target,
                                      String message, MessagingConfig cfg,
                                      LegacyComponentSerializer legacy) {
        // Split the format around {message} to apply different hover/click to each part
        int msgIdx = rawFormat.indexOf(message);
        if (msgIdx < 0) {
            // Message not found in format — just return the whole thing
            return legacy.deserialize(rawFormat);
        }

        String before = rawFormat.substring(0, msgIdx);
        String after = rawFormat.substring(msgIdx + message.length());

        // Build the prefix (contains sender name — apply hover)
        Component prefix = legacy.deserialize(before);
        if (cfg.hoverSenderEnabled && !cfg.hoverSenderText.isEmpty()) {
            String senderServer = sender.getCurrentServer()
                    .map(c -> c.getServerInfo().getName()).orElse("unknown");

            Component hoverText = Component.empty();
            for (int i = 0; i < cfg.hoverSenderText.size(); i++) {
                String line = cfg.hoverSenderText.get(i)
                        .replace("{player}", sender.getUsername())
                        .replace("{server}", senderServer);
                if (i > 0) hoverText = hoverText.append(Component.newline());
                hoverText = hoverText.append(legacy.deserialize(line));
            }
            prefix = prefix.hoverEvent(HoverEvent.showText(hoverText))
                    .clickEvent(ClickEvent.suggestCommand("/msg " + sender.getUsername() + " "));
        }

        // Build the message part (apply hover/click to copy)
        Component msgComponent = legacy.deserialize(message);
        if (cfg.hoverMessageEnabled && !cfg.hoverMessageText.isEmpty()) {
            Component hoverText = Component.empty();
            for (int i = 0; i < cfg.hoverMessageText.size(); i++) {
                if (i > 0) hoverText = hoverText.append(Component.newline());
                hoverText = hoverText.append(legacy.deserialize(cfg.hoverMessageText.get(i)));
            }
            msgComponent = msgComponent.hoverEvent(HoverEvent.showText(hoverText));

            if ("COPY_TO_CLIPBOARD".equalsIgnoreCase(cfg.messageClickAction)) {
                msgComponent = msgComponent.clickEvent(ClickEvent.copyToClipboard(message));
            } else if ("SUGGEST_COMMAND".equalsIgnoreCase(cfg.messageClickAction)) {
                msgComponent = msgComponent.clickEvent(ClickEvent.suggestCommand(message));
            }
        }

        Component suffix = legacy.deserialize(after);

        return prefix.append(msgComponent).append(suffix);
    }

    @Override
    public CompletableFuture<List<String>> suggestAsync(Invocation invocation) {
        String[] args = invocation.arguments();
        if (args.length <= 1) {
            String partial = args.length == 1 ? args[0].toLowerCase() : "";
            return CompletableFuture.completedFuture(
                    plugin.getProxy().getAllPlayers().stream()
                            .map(Player::getUsername)
                            .filter(name -> name.toLowerCase().startsWith(partial))
                            .collect(Collectors.toList()));
        }
        return CompletableFuture.completedFuture(Collections.emptyList());
    }

    @Override
    public boolean hasPermission(Invocation invocation) {
        return invocation.source().hasPermission("velocitools.command.msg");
    }
}
