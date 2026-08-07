package com.lamberta72miner.ui;

import com.lamberta72miner.camera.CameraProfile;
import com.lamberta72miner.config.MinerConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

public class MinerScreen extends Screen {
    private static final Component TITLE = Component.literal("Lamberta72Miner");
    
    private static final Map<String, String[]> ORE_MAP = new LinkedHashMap<>();
    static {
        ORE_MAP.put("Diamond Ore", new String[]{"minecraft:diamond_ore", "minecraft:deepslate_diamond_ore"});
        ORE_MAP.put("Iron Ore", new String[]{"minecraft:iron_ore", "minecraft:deepslate_iron_ore"});
        ORE_MAP.put("Gold Ore", new String[]{"minecraft:gold_ore", "minecraft:deepslate_gold_ore"});
        ORE_MAP.put("Emerald Ore", new String[]{"minecraft:emerald_ore", "minecraft:deepslate_emerald_ore"});
        ORE_MAP.put("Lapis Ore", new String[]{"minecraft:lapis_ore", "minecraft:deepslate_lapis_ore"});
        ORE_MAP.put("Redstone Ore", new String[]{"minecraft:redstone_ore", "minecraft:deepslate_redstone_ore"});
        ORE_MAP.put("Copper Ore", new String[]{"minecraft:copper_ore", "minecraft:deepslate_copper_ore"});
        ORE_MAP.put("Coal Ore", new String[]{"minecraft:coal_ore", "minecraft:deepslate_coal_ore"});
    }

    public MinerScreen() {
        super(TITLE);
    }

    @Override
    protected void init() {
        super.init();

        int centerX = this.width / 2;
        int topY = 40;

        // Start/Stop Button
        this.addRenderableWidget(Button.builder(getStartStopText(), button -> {
            MinerConfig.INSTANCE.setEnabled(!MinerConfig.INSTANCE.isEnabled());
            button.setMessage(getStartStopText());
        }).pos(centerX - 100, topY).size(200, 20).build());

        // Camera Profile Button (cycles through profiles)
        this.addRenderableWidget(Button.builder(
                Component.literal("Camera: " + MinerConfig.INSTANCE.getCameraProfile().getDisplayName()),
                button -> {
                    CameraProfile next = MinerConfig.INSTANCE.getCameraProfile().next();
                    MinerConfig.INSTANCE.setCameraProfile(next);
                    button.setMessage(Component.literal("Camera: " + next.getDisplayName()));
                }
        ).pos(centerX - 100, topY + 25).size(200, 20).build());

        // Camera Speed Slider
        this.addRenderableWidget(new CustomSlider(
                centerX - 100, topY + 50, 200, 20,
                Component.literal("Camera Speed"),
                MinerConfig.INSTANCE.getCameraSpeed(),
                0.5, 10.0,
                val -> MinerConfig.INSTANCE.setCameraSpeed(val.floatValue())
        ));

        // Camera Elasticity Slider
        this.addRenderableWidget(new CustomSlider(
                centerX - 100, topY + 75, 200, 20,
                Component.literal("Camera Elasticity"),
                MinerConfig.INSTANCE.getCameraElasticity(),
                0.0, 1.0,
                val -> MinerConfig.INSTANCE.setCameraElasticity(val.floatValue())
        ));

        // Movement Smoothing Slider
        this.addRenderableWidget(new CustomSlider(
                centerX - 100, topY + 100, 200, 20,
                Component.literal("Movement: Efficient ←→ Flowing"),
                MinerConfig.INSTANCE.getMovementSmoothing(),
                0.0, 1.0,
                val -> MinerConfig.INSTANCE.setMovementSmoothing(val.floatValue())
        ));

        // Scan Radius Slider
        this.addRenderableWidget(new CustomSlider(
                centerX - 100, topY + 125, 200, 20,
                Component.literal("Scan Radius: "),
                MinerConfig.INSTANCE.getScanRadius(),
                4.0, 32.0,
                val -> MinerConfig.INSTANCE.setScanRadius(val.intValue())
        ));

        // Ore Toggles
        int oreY = topY + 160;
        int index = 0;
        for (Map.Entry<String, String[]> entry : ORE_MAP.entrySet()) {
            String displayName = entry.getKey();
            String[] registryIds = entry.getValue();
            
            int col = index % 2;
            int row = index / 2;
            int x = centerX - 150 + (col * 155);
            int y = oreY + (row * 25);

            this.addRenderableWidget(Button.builder(getOreToggleText(displayName, registryIds), button -> {
                boolean active = isOreActive(registryIds);
                if (active) {
                    for (String id : registryIds) MinerConfig.INSTANCE.removeTargetOre(id);
                } else {
                    for (String id : registryIds) MinerConfig.INSTANCE.addTargetOre(id);
                }
                button.setMessage(getOreToggleText(displayName, registryIds));
            }).pos(x, y).size(145, 20).build());

            index++;
        }

        int bottomY = oreY + ((ORE_MAP.size() + 1) / 2) * 25 + 10;

        // Reset Button
        this.addRenderableWidget(Button.builder(Component.literal("Reset Defaults"), button -> {
            MinerConfig.INSTANCE.reset();
            this.rebuildWidgets(); // Re-initialize the screen to update values
        }).pos(centerX - 105, bottomY).size(100, 20).build());

        // Done Button
        this.addRenderableWidget(Button.builder(Component.literal("Done"), button -> {
            this.onClose();
        }).pos(centerX + 5, bottomY).size(100, 20).build());
    }

    private Component getStartStopText() {
        if (MinerConfig.INSTANCE.isEnabled()) {
            return Component.literal("■ Stop Mining").withStyle(ChatFormatting.RED);
        } else {
            return Component.literal("▶ Start Mining").withStyle(ChatFormatting.GREEN);
        }
    }

    private boolean isOreActive(String[] registryIds) {
        for (String id : registryIds) {
            if (!MinerConfig.INSTANCE.getTargetOres().contains(id)) {
                return false;
            }
        }
        return true;
    }

    private Component getOreToggleText(String name, String[] registryIds) {
        boolean active = isOreActive(registryIds);
        return Component.literal((active ? "✓ " : "✗ ") + name)
                .withStyle(active ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);
        context.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFF);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractBackground(context, mouseX, mouseY, delta);
        context.fill(0, 0, this.width, this.height, 0x80000000); // Dark semi-transparent background
    }

    private static class CustomSlider extends AbstractSliderButton {
        private final Component prefix;
        private final double min;
        private final double max;
        private final java.util.function.Consumer<Double> consumer;

        public CustomSlider(int x, int y, int width, int height, Component prefix, double currentValue, double min, double max, java.util.function.Consumer<Double> consumer) {
            super(x, y, width, height, Component.empty(), (currentValue - min) / (max - min));
            this.prefix = prefix;
            this.min = min;
            this.max = max;
            this.consumer = consumer;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            double actualValue = min + value * (max - min);
            if (max > 10.0) {
                this.setMessage(Component.literal(prefix.getString() + Math.round(actualValue)));
            } else {
                this.setMessage(Component.literal(prefix.getString() + " (" + String.format("%.2f", actualValue) + ")"));
            }
        }

        @Override
        protected void applyValue() {
            double actualValue = min + value * (max - min);
            consumer.accept(actualValue);
        }
    }
}
