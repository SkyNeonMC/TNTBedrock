package com.tntbedrock;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.IntConsumer;

public final class TntBedrockScreen extends Screen {
    private static final int WIDTH = 300;
    private static final int HALF = (WIDTH - 6) / 2;
    private static final int ESCAPE = 256;
    private static final String[] KEY_SHORT = {
            "screen.tntbedrock.key.auto",
            "screen.tntbedrock.key.hud",
            "screen.tntbedrock.key.build",
            "screen.tntbedrock.key.menu"
    };

    private final Screen parent;
    private final Button[] keyButtons = new Button[KEY_SHORT.length];
    private int listening = -1;

    public TntBedrockScreen(Screen parent) {
        super(Component.translatable("screen.tntbedrock.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        TntBedrockConfig cfg = TntBedrockClient.config();
        int left = this.width / 2 - WIDTH / 2;
        int top = Math.max(40, this.height / 2 - 108);

        this.addRenderableWidget(Button.builder(autoPlaceLabel(), b -> {
            TntBedrockClient.setAutoPlace(!TntBedrockClient.autoPlaceEnabled());
            b.setMessage(autoPlaceLabel());
        }).bounds(left, top, WIDTH, 20).build());

        this.addRenderableWidget(Button.builder(hudLabel(), b -> {
            TntBedrockClient.setHud(!TntBedrockClient.hudEnabled());
            b.setMessage(hudLabel());
        }).bounds(left, top + 22, WIDTH, 20).build());

        this.addRenderableWidget(Button.builder(igniteLabel(), b -> {
            cfg.autoIgnite = !cfg.autoIgnite;
            cfg.save();
            b.setMessage(igniteLabel());
        }).bounds(left, top + 46, HALF, 20).build());

        this.addRenderableWidget(Button.builder(aimLabel(), b -> {
            cfg.autoAim = !cfg.autoAim;
            cfg.save();
            b.setMessage(aimLabel());
        }).bounds(left + HALF + 6, top + 46, HALF, 20).build());

        this.addRenderableWidget(new IntSlider(left, top + 70, WIDTH, 20,
                Component.translatable("screen.tntbedrock.fuse"), 1, 20, cfg.fuseThreshold,
                v -> cfg.fuseThreshold = v));

        this.addRenderableWidget(new IntSlider(left, top + 92, WIDTH, 20,
                Component.translatable("screen.tntbedrock.clicks"), 1, 10, cfg.clicksPerTick,
                v -> cfg.clicksPerTick = v));

        this.addRenderableWidget(new IntSlider(left, top + 114, WIDTH, 20,
                Component.translatable("screen.tntbedrock.radius"), 3, 32, cfg.radius,
                v -> cfg.radius = v));

        int keyTop = top + 152;
        for (int i = 0; i < KEY_SHORT.length; i++) {
            final int index = i;
            int x = left + (i % 2) * (HALF + 6);
            int y = keyTop + (i / 2) * 22;
            Button button = Button.builder(keyLabel(i), b -> {
                this.listening = index;
                this.refreshKeys();
            }).bounds(x, y, HALF, 20).build();
            this.keyButtons[i] = button;
            this.addRenderableWidget(button);
        }

        this.addRenderableWidget(Button.builder(Component.translatable("screen.tntbedrock.close"), b -> this.onClose())
                .bounds(this.width / 2 - 60, top + 200, 120, 20).build());
    }

    private static Component autoPlaceLabel() {
        return Component.translatable("screen.tntbedrock.autoPlace",
                Component.translatable(TntBedrockClient.autoPlaceEnabled() ? "gui.yes" : "gui.no"));
    }

    private static Component hudLabel() {
        return Component.translatable("screen.tntbedrock.hud",
                Component.translatable(TntBedrockClient.hudEnabled() ? "gui.yes" : "gui.no"));
    }

    private static Component igniteLabel() {
        return Component.translatable("screen.tntbedrock.autoIgnite",
                Component.translatable(TntBedrockClient.config().autoIgnite ? "gui.yes" : "gui.no"));
    }

    private static Component aimLabel() {
        return Component.translatable("screen.tntbedrock.autoAim",
                Component.translatable(TntBedrockClient.config().autoAim ? "gui.yes" : "gui.no"));
    }

    private Component keyLabel(int index) {
        if (this.listening == index) {
            return Component.translatable("screen.tntbedrock.key.listening");
        }
        KeyMapping mapping = TntBedrockClient.keyMappings()[index];
        return Component.translatable("screen.tntbedrock.key", Component.translatable(KEY_SHORT[index]),
                mapping.getTranslatedKeyMessage());
    }

    private void refreshKeys() {
        for (int i = 0; i < this.keyButtons.length; i++) {
            if (this.keyButtons[i] != null) {
                this.keyButtons[i].setMessage(this.keyLabel(i));
            }
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.listening >= 0) {
            InputConstants.Key key;
            try {
                key = InputConstants.getKey(event);
            } catch (Exception ignored) {
                this.listening = -1;
                this.refreshKeys();
                return true;
            }
            if (key.getType() == InputConstants.Type.KEYBOARD && key.getValue() == ESCAPE) {
                this.listening = -1;
                this.refreshKeys();
                return true;
            }
            TntBedrockClient.keyMappings()[this.listening].setKey(key);
            KeyMapping.resetMapping();
            if (this.minecraft != null) {
                this.minecraft.options.save();
            }
            this.listening = -1;
            this.refreshKeys();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.extractBackground(graphics, mouseX, mouseY, partialTick);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int top = Math.max(40, this.height / 2 - 108);
        graphics.centeredText(this.font, this.title, this.width / 2, 20, 0xFFFFFFFF);

        int fuse = TntBedrockClient.nearestFuse();
        int count = TntBedrockClient.tntCount();
        Component status = fuse < 0
                ? Component.translatable("screen.tntbedrock.status.idle", count)
                : Component.translatable("screen.tntbedrock.status", count, fuse,
                String.format(Locale.ROOT, "%.2f", fuse / 20.0F));
        graphics.centeredText(this.font, status, this.width / 2, 34, 0xFFA0A0A0);
        graphics.centeredText(this.font, Component.translatable("screen.tntbedrock.keys"),
                this.width / 2, top + 140, 0xFF8A8A8A);
        graphics.centeredText(this.font, Component.translatable("screen.tntbedrock.key.hint"),
                this.width / 2, top + 224, 0xFF6A6A6A);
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
        if (this.minecraft != null) {
            this.minecraft.setScreenAndShow(this.parent);
        }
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
