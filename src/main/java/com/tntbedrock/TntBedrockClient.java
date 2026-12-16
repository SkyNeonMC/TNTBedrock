package com.tntbedrock;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;

public final class TntBedrockClient implements ClientModInitializer {
    public static final String MOD_ID = "tntbedrock";
    public static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(MOD_ID);

    private static final int BAR_SEGMENTS = 10;
    private static final int MAX_FUSE = 80;

    private static TntBedrockConfig config;
    private static KeyMapping autoPlaceKey;
    private static KeyMapping hudKey;
    private static KeyMapping buildKey;
    private static KeyMapping menuKey;
    private static boolean autoPlace;
    private static boolean hud;
    private static boolean blasted;
    private static int attempts;
    private static int lastTntId = -1;
    private boolean[] held = new boolean[4];

    @Override
    public void onInitializeClient() {
        config = TntBedrockConfig.load();
        autoPlace = config.autoPlaceDefault;
        hud = config.hudDefault;

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        autoPlaceKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.tntbedrock.autoplace", InputConstants.Type.KEYBOARD, InputConstants.KEY_UP, category));
        hudKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.tntbedrock.hud", InputConstants.Type.KEYBOARD, InputConstants.KEY_I, category));
        buildKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.tntbedrock.build", InputConstants.Type.KEYBOARD, InputConstants.KEY_DOWN, category));
        menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.tntbedrock.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_J, category));

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        TntBedrockCommand.register(this);
    }

    public static void openScreen() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreenAndShow(new TntBedrockScreen(null));
    }

    public static void toggleAutoPlace() {
        autoPlace = !autoPlace;
        notify(Minecraft.getInstance(), Component.translatable(autoPlace ? "msg.tntbedrock.on" : "msg.tntbedrock.off"));
    }

    public static TntBedrockConfig config() {
        return config;
    }

    public static KeyMapping[] keyMappings() {
        return new KeyMapping[]{autoPlaceKey, hudKey, buildKey, menuKey};
    }

    public static boolean autoPlaceEnabled() {
        return autoPlace;
    }

    public static void setAutoPlace(boolean value) {
        autoPlace = value;
    }

    public static boolean hudEnabled() {
        return hud;
    }

    public static void setHud(boolean value) {
        hud = value;
    }

    public static int attempts() {
        return attempts;
    }

    public static int nearestFuse() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || config == null) {
            return -1;
        }
        PrimedTnt tnt = nearestTnt(mc.level, mc.player, config.radius);
        return tnt == null ? -1 : tnt.getFuse();
    }

    public static int tntCount() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || config == null) {
            return 0;
        }
        return mc.level.getEntitiesOfClass(PrimedTnt.class, mc.player.getBoundingBox().inflate(config.radius)).size();
    }

    private void onClientTick(Minecraft mc) {
        AutoBuilder.tick(mc);
        if (quietTicks > 0) {
            quietTicks--;
        }

        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            return;
        }

        PrimedTnt tnt = nearestTnt(level, player, config.radius);
        BlockPos target = lookedAtBedrock(mc, level);

        if (tnt == null) {
            lastTntId = -1;
            if (blasted) {
                blasted = false;
                if (hud) {
                    notify(mc, Component.translatable("hud.tntbedrock.finished", attempts));
                }
            } else if (hud && !AutoBuilder.busy() && quietTicks == 0) {
                message(mc, Component.translatable("hud.tntbedrock.idle"));
            }
            return;
        }

        int fuse = tnt.getFuse();
        boolean window = fuse > 0 && fuse <= config.fuseThreshold;
        if (window) {
            blasted = true;
            if (lastTntId != tnt.getId()) {
                lastTntId = tnt.getId();
                attempts++;
            }
            autoPlaceOnce(mc, player);
        }

        if (hud && !AutoBuilder.busy() && quietTicks == 0) {
            Component state = Component.translatable(window ? "hud.tntbedrock.now" : "hud.tntbedrock.wait");
            Component line = Component.translatable("hud.tntbedrock.line",
                    fuse, String.format(Locale.ROOT, "%.2f", fuse / 20.0F), bar(fuse), state, attempts);
            if (target != null) {
                line = line.copy().append(Component.translatable("hud.tntbedrock.target",
                        target.getX(), target.getY(), target.getZ()));
            }
            if (!autoPlace) {
                line = line.copy().append(Component.translatable("hud.tntbedrock.off"));
            }
            message(mc, line);
        }
    }

    public static boolean handleKey(net.minecraft.client.input.KeyEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui != null && mc.gui.screen() != null) {
            return false;
        }
        KeyMapping[] keys = keyMappings();
        for (int i = 0; i < keys.length; i++) {
            KeyMapping km = keys[i];
            if (km != null && km.key != null && km.key.getType() == InputConstants.Type.KEYBOARD && km.matches(event)) {
                LOG.info("key press {} key={}", i, event.key());
                press(mc, i);
                return true;
            }
        }
        return false;
    }

    private static void press(Minecraft mc, int index) {
        switch (index) {
            case 0 -> {
                autoPlace = !autoPlace;
                notify(mc, Component.translatable(autoPlace ? "msg.tntbedrock.on" : "msg.tntbedrock.off"));
            }
            case 1 -> {
                hud = !hud;
                notify(mc, Component.translatable(hud ? "msg.tntbedrock.hudon" : "msg.tntbedrock.hudoff"));
            }
            case 2 -> AutoBuilder.start(mc);
            default -> mc.setScreenAndShow(new TntBedrockScreen(null));
        }
    }

    private static String bar(int fuse) {
        int filled = Math.max(0, Math.min(BAR_SEGMENTS, fuse * BAR_SEGMENTS / MAX_FUSE));
        StringBuilder sb = new StringBuilder(BAR_SEGMENTS);
        for (int i = 0; i < BAR_SEGMENTS; i++) {
            sb.append(i < filled ? '\u258D' : '\u2581');
        }
        return sb.toString();
    }

    private void autoPlaceOnce(Minecraft mc, LocalPlayer player) {
        if (!autoPlace || !isHoldingPiston(player)) {
            return;
        }
        if (mc.gameMode == null) {
            return;
        }
        BlockHitResult hit = null;
        Rig rig = AutoBuilder.rig();
        if (rig != null && config.autoAim) {
            Vec3 point = rig.aimPoint();
            aimAt(player, point);
            hit = new BlockHitResult(point, rig.side, rig.obsidian, false);
        } else if (mc.hitResult instanceof BlockHitResult cross && mc.hitResult.getType() == HitResult.Type.BLOCK) {
            hit = cross;
        }
        if (hit == null) {
            return;
        }
        for (int i = 0; i < config.clicksPerTick; i++) {
            mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        }
    }

    private static void aimAt(LocalPlayer player, Vec3 target) {
        Vec3 eye = player.getEyePosition();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(Math.atan2(-dy, horiz));
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.setYHeadRot(yaw);
    }

    private static boolean isHoldingPiston(LocalPlayer player) {
        ItemStack stack = player.getMainHandItem();
        return stack.is(Items.PISTON) || stack.is(Items.STICKY_PISTON);
    }

    private static PrimedTnt nearestTnt(ClientLevel level, LocalPlayer player, int radius) {
        List<PrimedTnt> list = level.getEntitiesOfClass(PrimedTnt.class, player.getBoundingBox().inflate(radius));
        PrimedTnt best = null;
        int bestFuse = Integer.MAX_VALUE;
        for (PrimedTnt tnt : list) {
            int fuse = tnt.getFuse();
            if (fuse <= 0 || fuse >= bestFuse) {
                continue;
            }
            best = tnt;
            bestFuse = fuse;
        }
        return best;
    }

    private static BlockPos lookedAtBedrock(Minecraft mc, ClientLevel level) {
        if (mc.hitResult instanceof BlockHitResult hit && mc.hitResult.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            if (level.getBlockState(pos).is(Blocks.BEDROCK)) {
                return pos;
            }
        }
        return null;
    }

    private static void message(Minecraft mc, Component text) {
        if (mc.gui != null && mc.gui.hud != null) {
            mc.gui.hud.setOverlayMessage(text, false);
        }
    }

    private static void notify(Minecraft mc, Component text) {
        message(mc, text);
        quiet(60);
    }

    public static void quiet(int ticks) {
        quietTicks = ticks;
    }

    private static int quietTicks;
}
