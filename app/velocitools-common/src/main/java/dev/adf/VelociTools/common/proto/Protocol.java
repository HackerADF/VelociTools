package dev.adf.VelociTools.common.proto;

import dev.adf.VelociTools.common.security.Hmac;

public final class Protocol {
    private Protocol() {}

    public static final String TYPE_SNAPSHOT_PUSH = "SNAPSHOT_PUSH";
    public static final String TYPE_STAFF_ALERT = "STAFF_ALERT";
    public static final String TYPE_BROADCAST = "BROADCAST";
    public static final String TYPE_SERVER_HEALTH = "SERVER_HEALTH";
    public static final String TYPE_STAFF_CHAT = "STAFF_CHAT";

    public static String signBase(MessageEnvelope env) {
        return env.type + "|" + env.ts + "|" + (env.payloadJson == null ? "" : env.payloadJson);
    }

    public static void sign(MessageEnvelope env, String secret) {
        env.sig = Hmac.hmacSha256Hex(secret, signBase(env));
    }

    public static boolean verify(MessageEnvelope env, String secret, int replayWindowSeconds) {
        if (env == null || env.type == null || env.sig == null) return false;

        long now = System.currentTimeMillis();
        long delta = Math.abs(now - env.ts);
        long maxDelta = replayWindowSeconds * 1000L;
        if (delta > maxDelta) return false;

        String expected = Hmac.hmacSha256Hex(secret, signBase(env));
        return constantTimeEquals(expected, env.sig);
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        if (a.length() != b.length()) return false;
        int res = 0;
        for (int i = 0; i < a.length(); i++) {
            res |= a.charAt(i) ^ b.charAt(i);
        }
        return res == 0;
    }
}
