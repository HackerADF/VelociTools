package dev.adf.VelociTools.velocity;

import com.velocitypowered.api.scheduler.ScheduledTask;
import dev.adf.VelociTools.common.config.AnnouncementConfig;
import dev.adf.VelociTools.common.model.Broadcast;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class AnnouncementScheduler {

    private final VelociToolsVelocity plugin;
    private AnnouncementConfig config;
    private ScheduledTask task;
    private final AtomicInteger index = new AtomicInteger(0);

    public AnnouncementScheduler(VelociToolsVelocity plugin, AnnouncementConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public void start() {
        stop();
        if (config == null || !config.enabled || config.announcements.isEmpty()) return;

        int interval = Math.max(10, config.intervalSeconds);
        task = plugin.getProxy().getScheduler().buildTask(plugin, this::tick)
                .repeat(interval, TimeUnit.SECONDS)
                .schedule();
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public boolean isRunning() {
        return task != null;
    }

    public void reload(AnnouncementConfig newConfig) {
        this.config = newConfig;
        index.set(0);
        if (newConfig.enabled) {
            start();
        } else {
            stop();
        }
    }

    public void toggle() {
        if (isRunning()) {
            stop();
            config.enabled = false;
        } else {
            config.enabled = true;
            start();
        }
    }

    private void tick() {
        if (config == null || config.announcements.isEmpty()) return;

        List<AnnouncementConfig.Announcement> announcements = config.announcements;
        AnnouncementConfig.Announcement announcement;

        if ("random".equalsIgnoreCase(config.order)) {
            announcement = announcements.get(
                    ThreadLocalRandom.current().nextInt(announcements.size()));
        } else {
            int idx = index.getAndUpdate(i -> (i + 1) % announcements.size());
            announcement = announcements.get(idx);
        }

        String message = announcement.message
                .replace("{online}", String.valueOf(plugin.getProxy().getPlayerCount()))
                .replace("{servers}", String.valueOf(plugin.getProxy().getAllServers().size()));

        if (announcement.servers == null || announcement.servers.isEmpty()) {
            // Broadcast to all servers
            plugin.sendBroadcast(new Broadcast(message, "Announcement"));
        } else {
            // Broadcast to specific servers only
            for (String serverName : announcement.servers) {
                plugin.sendBroadcast(new Broadcast(message, "Announcement", serverName));
            }
        }
    }
}
