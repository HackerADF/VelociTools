package dev.adf.VelociTools.common.model;

import java.util.List;
import java.util.Map;

public class NetworkSnapshot {
    public long proxyUptimeMs;
    public int globalOnline;
    public Map<String, Integer> serverOnline;
    public Map<String, List<String>> serverPlayers;
    public Map<String, ServerHealth> serverHealth;
    public long generatedAt;
    public List<String> onlineStaff;

    public NetworkSnapshot() {}
}