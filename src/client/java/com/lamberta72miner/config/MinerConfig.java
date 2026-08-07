package com.lamberta72miner.config;

import com.lamberta72miner.Lamberta72Miner;
import com.lamberta72miner.camera.CameraProfile;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.registries.BuiltInRegistries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

public class MinerConfig {
    public static final MinerConfig INSTANCE = new MinerConfig();

    private static final Path CONFIG_PATH = net.fabricmc.loader.api.FabricLoader.getInstance()
            .getConfigDir().resolve("lamberta72miner.json");

    private boolean enabled;
    private CameraProfile cameraProfile;
    private float cameraSpeed;
    private float cameraElasticity;
    private float movementSmoothing;
    private Set<String> targetOres;
    private int scanRadius;
    private float miningReach;

    private MinerConfig() {
        reset();
    }

    public void reset() {
        this.enabled = false;
        this.cameraProfile = CameraProfile.EASE_IN_OUT;
        this.cameraSpeed = 2.0f;
        this.cameraElasticity = 0.0f;
        this.movementSmoothing = 0.5f;
        this.targetOres = new HashSet<>(); // Empty by default; user selects what to mine
        this.scanRadius = 16;
        this.miningReach = 4.5f;
    }

    // ---------------------------------------------------------------
    // JSON Persistence
    // ---------------------------------------------------------------

    /**
     * Load configuration from disk. Called once during client initialization.
     * If the file doesn't exist, keeps the defaults and writes a fresh config.
     */
    public void load() {
        if (!Files.exists(CONFIG_PATH)) {
            Lamberta72Miner.LOGGER.info("No config file found, creating default at {}", CONFIG_PATH);
            save();
            return;
        }

        try {
            String json = Files.readString(CONFIG_PATH);
            JsonObject obj = JsonParser.parseString(json).getAsJsonObject();

            if (obj.has("cameraProfile")) {
                try {
                    this.cameraProfile = CameraProfile.valueOf(obj.get("cameraProfile").getAsString());
                } catch (IllegalArgumentException ignored) {}
            }
            if (obj.has("cameraSpeed")) this.cameraSpeed = obj.get("cameraSpeed").getAsFloat();
            if (obj.has("cameraElasticity")) this.cameraElasticity = obj.get("cameraElasticity").getAsFloat();
            if (obj.has("movementSmoothing")) this.movementSmoothing = obj.get("movementSmoothing").getAsFloat();
            if (obj.has("scanRadius")) this.scanRadius = obj.get("scanRadius").getAsInt();
            if (obj.has("miningReach")) this.miningReach = obj.get("miningReach").getAsFloat();

            if (obj.has("targetOres")) {
                JsonArray oresArray = obj.getAsJsonArray("targetOres");
                this.targetOres = new HashSet<>();
                for (int i = 0; i < oresArray.size(); i++) {
                    this.targetOres.add(oresArray.get(i).getAsString());
                }
            }

            Lamberta72Miner.LOGGER.info("Loaded config from {}", CONFIG_PATH);
        } catch (IOException | RuntimeException e) {
            Lamberta72Miner.LOGGER.warn("Failed to load config, using defaults: {}", e.getMessage());
        }
    }

    /**
     * Save current configuration to disk as pretty-printed JSON.
     * Called whenever settings are modified (ore toggles, camera changes, etc.).
     */
    public void save() {
        JsonObject obj = new JsonObject();
        obj.addProperty("cameraProfile", this.cameraProfile.name());
        obj.addProperty("cameraSpeed", this.cameraSpeed);
        obj.addProperty("cameraElasticity", this.cameraElasticity);
        obj.addProperty("movementSmoothing", this.movementSmoothing);
        obj.addProperty("scanRadius", this.scanRadius);
        obj.addProperty("miningReach", this.miningReach);

        JsonArray oresArray = new JsonArray();
        for (String ore : this.targetOres) {
            oresArray.add(ore);
        }
        obj.add("targetOres", oresArray);

        try {
            Gson gson = new GsonBuilder().setPrettyPrinting().create();
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, gson.toJson(obj));
            Lamberta72Miner.LOGGER.info("Saved config to {}", CONFIG_PATH);
        } catch (IOException e) {
            Lamberta72Miner.LOGGER.error("Failed to save config: {}", e.getMessage());
        }
    }

    // ---------------------------------------------------------------
    // Getters and Setters
    // ---------------------------------------------------------------

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public CameraProfile getCameraProfile() { return cameraProfile; }
    public void setCameraProfile(CameraProfile cameraProfile) {
        this.cameraProfile = cameraProfile;
        save();
    }

    public float getCameraSpeed() { return cameraSpeed; }
    public void setCameraSpeed(float cameraSpeed) {
        this.cameraSpeed = Math.max(0.5f, Math.min(10.0f, cameraSpeed));
        save();
    }

    public float getCameraElasticity() { return cameraElasticity; }
    public void setCameraElasticity(float cameraElasticity) {
        this.cameraElasticity = Math.max(0.0f, Math.min(1.0f, cameraElasticity));
        save();
    }

    public float getMovementSmoothing() { return movementSmoothing; }
    public void setMovementSmoothing(float movementSmoothing) {
        this.movementSmoothing = Math.max(0.0f, Math.min(1.0f, movementSmoothing));
        save();
    }

    public Set<String> getTargetOres() { return targetOres; }
    public void setTargetOres(Set<String> targetOres) {
        this.targetOres = targetOres;
        save();
    }

    public int getScanRadius() { return scanRadius; }
    public void setScanRadius(int scanRadius) {
        this.scanRadius = scanRadius;
        save();
    }

    public float getMiningReach() { return miningReach; }
    public void setMiningReach(float miningReach) {
        this.miningReach = miningReach;
        save();
    }

    public void addTargetOre(String oreId) {
        this.targetOres.add(oreId);
        save();
    }

    public void removeTargetOre(String oreId) {
        this.targetOres.remove(oreId);
        save();
    }

    public boolean isOreTarget(Block block) {
        return this.targetOres.contains(BuiltInRegistries.BLOCK.getKey(block).toString());
    }
}
