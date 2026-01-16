package dev.adf.VelociTools.common.proto;

public class MessageEnvelope {
    public String type;
    public String requestId;
    public long ts;
    public String payloadJson;
    public String sig;

    public MessageEnvelope() {}

    public MessageEnvelope(String type, String payloadJson) {
        this.type = type;
        this.payloadJson = payloadJson;
        this.ts = System.currentTimeMillis();
    }
}
