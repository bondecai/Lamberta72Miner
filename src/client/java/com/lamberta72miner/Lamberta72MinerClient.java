package com.lamberta72miner;

import com.lamberta72miner.config.MinerConfig;
import com.lamberta72miner.mining.MiningController;
import com.lamberta72miner.ui.MinerScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public class Lamberta72MinerClient implements ClientModInitializer {
    private static final MiningController MINING_CONTROLLER = new MiningController();
    private static KeyMapping openMenuKey;

    @Override
    public void onInitializeClient() {
        Lamberta72Miner.LOGGER.info("Lamberta72Miner Client initialized.");
        MinerConfig.INSTANCE.load();

        openMenuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lamberta72miner.open_menu",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_GRAVE_ACCENT,
                KeyMapping.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new MinerScreen());
                }
            }

            if (client.player != null && client.level != null) {
                MINING_CONTROLLER.tick(client);
                com.lamberta72miner.debug.DebugRenderer.tick(client);
            }
        });

        // Camera runs on the render thread for framerate-synced smooth movement
        LevelRenderEvents.START_MAIN.register(context -> {
            net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
            if (client.player != null && MinerConfig.INSTANCE.isEnabled()) {
                MINING_CONTROLLER.getCameraController().onRenderFrame();
            }
        });
    }

    public static MiningController getMiningController() {
        return MINING_CONTROLLER;
    }
}

