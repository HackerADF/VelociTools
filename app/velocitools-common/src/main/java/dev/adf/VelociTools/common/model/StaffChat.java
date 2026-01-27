package dev.adf.VelociTools.common.model;

public class StaffChat {
    public String player;
    public String server;
    public String group;
    public String message;

    public StaffChat() {}

    public StaffChat(String player, String server, String group, String message) {
        this.player = player;
        this.server = server;
        this.group = group;
        this.message = message;
    }
}
