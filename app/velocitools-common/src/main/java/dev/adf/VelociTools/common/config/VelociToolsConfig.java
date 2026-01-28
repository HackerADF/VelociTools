package dev.adf.VelociTools.common.config;

public class VelociToolsConfig {
    public static final String DEFAULT_SECRET = "CHANGE_ME_LONG_RANDOM_SECRET";

    public String secret = DEFAULT_SECRET;
    public int replayWindowSeconds = 30;
    public int pushIntervalSeconds = 2;
    public boolean staffAlerts = true;
    public String maintenanceFallbackServer = "";
}
