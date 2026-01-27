package dev.adf.VelociTools.common.model;

public class Broadcast {
    public String message;
    public String sender;
    public String targetServer;

    public Broadcast() {}

    public Broadcast(String message, String sender) {
        this.message = message;
        this.sender = sender;
        this.targetServer = null;
    }

    public Broadcast(String message, String sender, String targetServer) {
        this.message = message;
        this.sender = sender;
        this.targetServer = targetServer;
    }
}
