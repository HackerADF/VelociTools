package dev.adf.VelociTools.common.util;

import dev.adf.VelociTools.common.config.VelociToolsConfig;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

public final class ConfigIO {
    private ConfigIO() {}

    public static VelociToolsConfig loadOrCreate(File dataFolder) {
        if (!dataFolder.exists()) dataFolder.mkdirs();

        File f = new File(dataFolder, "config.json");
        if (!f.exists()) {
            VelociToolsConfig cfg = new VelociToolsConfig();
            cfg.secret = generateSecret();
            write(f, Json.GSON.toJson(cfg));
            return cfg;
        }

        try {
            String json = readAll(f);
            VelociToolsConfig cfg = Json.GSON.fromJson(json, VelociToolsConfig.class);
            if (cfg == null) cfg = new VelociToolsConfig();
            if (cfg.secret == null || cfg.secret.trim().isEmpty()) cfg.secret = generateSecret();
            if (cfg.replayWindowSeconds <= 0) cfg.replayWindowSeconds = 30;
            return cfg;
        } catch (Exception e) {
            VelociToolsConfig cfg = new VelociToolsConfig();
            write(f, Json.GSON.toJson(cfg));
            return cfg;
        }
    }

    private static String readAll(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) != -1) baos.write(buf, 0, r);
            return baos.toString(StandardCharsets.UTF_8);
        }
    }

    private static String generateSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        StringBuilder sb = new StringBuilder(64);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b & 0xff));
        }
        return sb.toString();
    }

    private static void write(File f, String contents) {
        try (OutputStream out = new FileOutputStream(f)) {
            out.write(contents.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.err.println("[VelociTools] Failed to write config " + f.getAbsolutePath() + ": " + e.getMessage());
        }
    }
}
