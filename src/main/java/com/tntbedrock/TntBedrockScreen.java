package com.tntbedrock;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.IntConsumer;

public final class TntBedrockScreen extends Screen {
    private static final int WIDTH = 300;

    public TntBedrockScreen() {
        super(Component.translatable("screen.tntbedrock.title"));
    }

    @Override
    protected void init() {
        TntBedrockConfig cfg = TntBedrockClient.config();
        int left = this.width / 2 - WIDTH / 2;
        int y = Math.max(56, this.height / 2 - 92);

        this.addRenderableWidget(Button.builder(autoPlaceLabel(), b -> {
            TntBedrockClient.setAutoPlace(!TntBedrockClient.autoPlaceEnabled());
            b.setMessage(autoPlaceLabel());
        }).bounds(left, y, WIDTH, 20).build());

        this.addRenderableWidget(Button.builder(hudLabel(), b -> {
            TntBedrockClient.setHud(!TntBedrockClient.hudEnabled());
            b.setMessage(hudLabel());
        }).bounds(left, y + 24, WIDTH, 20).build());

        this.addRenderableWidget(new IntSlider(left, y + 52, WIDTH, 20,
                Component.translatable("screen.tntbedrock.fuse"), 1, 20, cfg.fuseThreshold,
                v -> cfg.fuseThreshold = v));

        this.addRenderableWidget(new IntSlider(left, y + 76, WIDTH, 20,
                Component.translatable("screen.tntbedrock.clicks"), 1, 10, cfg.clicksPerTick,
                v -> cfg.clicksPerTick = v));

        this.addRenderableWidget(new IntSlider(left, y + 100, WIDTH, 20,
                Component.translatable("screen.tntbedrock.radius"), 3, 32, cfg.radius,
                v -> cfg.radius = v));

        this.addRenderableWidget(Button.builder(Component.translatable("screen.tntbedrock.close"), b -> this.onClose())
                .bounds(this.width / 2 - 60, y + 128, 120, 20).build());
    }

    private static Component autoPlaceLabel() {
        return Component.translatable("screen.tntbedrock.autoPlace",
                Component.translatable(TntBedrockClient.autoPlaceEnabled() ? "gui.yes" : "gui.no"));
    }

    private static Component hudLabel() {
        return Component.translatable("screen.tntbedrock.hud",
                Component.translatable(TntBedrockClient.hudEnabled() ? "gui.yes" : "gui.no"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractBackground(graphics, mouseX, mouseY, partialTick);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);

        int fuse = TntBedrockClient.nearestFuse();
        int count = TntBedrockClient.tntCount();
        Component status = fuse < 0
                ? Component.translatable("screen.tntbedrock.status.idle", count)
                : Component.translatable("screen.tntbedrock.status", count, fuse,
                String.format(Locale.ROOT, "%.2f", fuse / 20.0F));
        graphics.centeredText(this.font, status, this.width / 2, 38, 0xFFA0A0A0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        TntBedrockConfig cfg = TntBedrockClient.config();
        cfg.autoPlaceDefault = TntBedrockClient.autoPlaceEnabled();
        cfg.hudDefault = TntBedrockClient.hudEnabled();
        cfg.save();
        this.minecraft.setScreenAndShow(null);
    }

    private static final class IntSlider extends AbstractSliderButton {
        private final Component label;
        private final int min;
        private final int max;
        private final IntConsumer setter;

        IntSlider(int x, int y, int width, int height, Component label, int min, int max, int value, IntConsumer setter) {
            super(x, y, width, height, label, (value - min) / (double) (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.setter = setter;
            this.updateMessage();
        }

        private int intValue() {
            return (int) Math.round(this.min + this.value * (this.max - this.min));
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.translatable("screen.tntbedrock.value", this.label, this.intValue()));
        }

        @Override
        protected void applyValue() {
            this.setter.accept(this.intValue());
        }
    }
}
