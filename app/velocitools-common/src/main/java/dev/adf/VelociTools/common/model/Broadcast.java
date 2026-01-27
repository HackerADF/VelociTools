package dev.adf.VelociTools.common.model;

public class Broadcast {
    public String message;
    public String sender;

    public Broadcast() {}

    public Broadcast(String message, String sender) {
        this.message = message;
        this.sender = sender;
    }
}
