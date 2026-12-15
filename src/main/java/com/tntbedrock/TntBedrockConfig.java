package com.tntbedrock;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class TntBedrockConfig {
    public boolean autoPlaceDefault = false;
    public boolean hudDefault = true;
    public boolean autoIgnite = false;
    public boolean autoAim = true;
    public boolean buildJump = true;
    public int fuseThreshold = 4;
    public int clicksPerTick = 2;
    public int radius = 12;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("tntbedrock.json");
    }

    public static TntBedrockConfig load() {
        Path file = path();
        TntBedrockConfig cfg = new TntBedrockConfig();
        if (Files.exists(file)) {
            try {
                TntBedrockConfig read = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), TntBedrockConfig.class);
                if (read != null) {
                    cfg = read;
                }
            } catch (Exception ignored) {
            }
        }
        cfg.save();
        return cfg;
    }

    public void save() {
        clamp();
        try {
            Files.writeString(path(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    private void clamp() {
        fuseThreshold = Math.max(1, Math.min(20, fuseThreshold));
        clicksPerTick = Math.max(1, Math.min(10, clicksPerTick));
        radius = Math.max(3, Math.min(32, radius));
    }
}
