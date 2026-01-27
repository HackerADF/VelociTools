package dev.adf.VelociTools.common.model;

public class StaffAlert {
    public String alertType; // "join", "leave", "switch"
    public String player;
    public String server;     // current/target server (for join/switch)
    public String fromServer; // previous server (for switch)

    public StaffAlert() {}

    public StaffAlert(String alertType, String player, String server, String fromServer) {
        this.alertType = alertType;
        this.player = player;
        this.server = server;
        this.fromServer = fromServer;
    }

    public static StaffAlert join(String player, String server) {
        return new StaffAlert("join", player, server, null);
    }

    public static StaffAlert leave(String player) {
        return new StaffAlert("leave", player, null, null);
    }

    public static StaffAlert switchServer(String player, String from, String to) {
        return new StaffAlert("switch", player, to, from);
    }
}
