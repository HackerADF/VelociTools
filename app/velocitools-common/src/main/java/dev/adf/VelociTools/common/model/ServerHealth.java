package dev.adf.VelociTools.common.model;

public class ServerHealth {
    public String serverName;
    public double tps;
    public long memoryUsedMB;
    public long memoryMaxMB;

    public ServerHealth() {}

    public ServerHealth(String serverName, double tps, long memoryUsedMB, long memoryMaxMB) {
        this.serverName = serverName;
        this.tps = tps;
        this.memoryUsedMB = memoryUsedMB;
        this.memoryMaxMB = memoryMaxMB;
    }
}
