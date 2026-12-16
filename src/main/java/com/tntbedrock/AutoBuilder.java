package com.tntbedrock;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class AutoBuilder {
    private static final int WAIT = 14;
    private static final int TRIES = 3;
    private static final int STALL = 420;
    private static final int WALK_TIMEOUT = 260;
    private static final int JUMP_TICKS = 10;
    private static final double ARRIVE = 0.6;

    private enum Action {PLACE, OPEN, IGNITE}

    private record Step(BlockPos pos, Item item, Block block, Action action, Direction dir) {
    }

    private record Plan(Vec3 target, BlockPos pos, Direction face, BlockHitResult hit) {
    }

    private static AutoBuilder active;
    private static Rig builtRig;

    private final Rig rig;
    private final List<Step> steps;
    private final boolean ignite;
    private int index;
    private int phase;
    private int wait;
    private int tries;
    private int stall;
    private int giveWait;
    private int jumpTicks;
    private int pushAway;
    private int walkTicks;
    private int stuckTicks;
    private double lastHoriz;
    private BlockPos walkTarget;
    private BlockPos spotCache;
    private int spotCacheIndex = -1;
    private final Set<BlockPos> badSpots = new HashSet<>();
    private Plan plan;

    private AutoBuilder(Rig rig, List<Step> steps, boolean ignite) {
        this.rig = rig;
        this.steps = steps;
        this.ignite = ignite;
        this.phase = 0;
        this.lastHoriz = Double.MAX_VALUE;
    }

    public static Rig rig() {
        return builtRig;
    }

    public static boolean busy() {
        return active != null;
    }

    public static void cancel(Minecraft mc) {
        if (active != null) {
            active = null;
            release(mc);
            overlay(mc, Component.translatable("build.tntbedrock.cancel"));
        }
    }

    public static void start(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.gameMode == null) {
            return;
        }
        if (active != null) {
            cancel(mc);
            return;
        }
        BlockPos target = null;
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK
                && mc.hitResult instanceof BlockHitResult hit
                && level.getBlockState(hit.getBlockPos()).getBlock() == Blocks.BEDROCK) {
            target = hit.getBlockPos();
        }
        if (target == null) {
            overlay(mc, Component.translatable("build.tntbedrock.need"));
            TntBedrockClient.LOG.info("build: no bedrock under crosshair, hit={}", mc.hitResult);
            return;
        }
        if (!level.getBlockState(target.above()).canBeReplaced()) {
            overlay(mc, Component.translatable("build.tntbedrock.occupied"));
            TntBedrockClient.LOG.info("build: above occupied at {}", target);
            return;
        }
        Rig rig = Rig.of(target, Rig.sideOf(target, player.position()));
        boolean doIgnite = TntBedrockClient.config().autoIgnite;
        List<Step> steps = plan(rig, doIgnite);
        active = new AutoBuilder(rig, steps, doIgnite);
        overlay(mc, Component.translatable("build.tntbedrock.start", steps.size()));
        TntBedrockClient.LOG.info("build: start bedrock={} steps={}", target, steps.size());
    }

    private static List<Step> plan(Rig rig, boolean ignite) {
        Direction back = rig.side.getOpposite();
        List<Step> list = new ArrayList<>();
        list.add(new Step(rig.obsidian, Items.OBSIDIAN, Blocks.OBSIDIAN, Action.PLACE, Direction.DOWN));
        list.add(new Step(rig.cobble, Items.COBBLESTONE, Blocks.COBBLESTONE, Action.PLACE, Direction.DOWN));
        list.add(new Step(rig.piston, Items.PISTON, Blocks.PISTON, Action.PLACE, Direction.DOWN));
        list.add(new Step(rig.tnt1, Items.TNT, Blocks.TNT, Action.PLACE, Direction.DOWN));
        list.add(new Step(rig.tnt2, Items.TNT, Blocks.TNT, Action.PLACE, Direction.DOWN));
        list.add(new Step(rig.trapdoor, Items.OAK_TRAPDOOR, Blocks.OAK_TRAPDOOR, Action.PLACE, back));
        list.add(new Step(rig.trapdoor, null, null, Action.OPEN, rig.side));
        list.add(new Step(rig.lever, Items.LEVER, Blocks.LEVER, Action.PLACE, back));
        if (ignite) {
            list.add(new Step(rig.lever, null, null, Action.IGNITE, rig.side));
        }
        return list;
    }

    public static void tick(Minecraft mc) {
        if (active != null) {
            active.step(mc);
        }
    }

    private void step(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || mc.gameMode == null) {
            abort(mc, Component.translatable("build.tntbedrock.interrupted"));
            return;
        }
        if (jumpTicks > 0 && --jumpTicks == 0) {
            mc.options.keyJump.setDown(false);
        }
        if (walkTarget != null) {
            walkTo(mc, player);
            return;
        }
        if (index >= steps.size()) {
            finish(mc);
            return;
        }
        if (++stall > STALL) {
            abort(mc, Component.translatable("build.tntbedrock.stuck", index + 1));
            return;
        }
        if (giveWait > 0) {
            giveWait--;
        }
        Step step = steps.get(index);

        if (phase == 2) {
            if (settled(level, step)) {
                advance();
            } else if (--wait <= 0) {
                if (++tries > TRIES) {
                    abort(mc, Component.translatable("build.tntbedrock.retry", index + 1));
                } else {
                    phase = 0;
                    plan = null;
                }
            }
            return;
        }

        if (step.action() == Action.PLACE) {
            if (level.getBlockState(step.pos()).getBlock() == step.block()) {
                advance();
                return;
            }
            BlockState state = level.getBlockState(step.pos());
            if (!state.canBeReplaced()) {
                abort(mc, Component.translatable("build.tntbedrock.blocked", coords(step.pos())));
                return;
            }
            if (insidePlayer(player, step.pos())) {
                BlockPos away = freeSpot(level, player);
                if (away != null) {
                    startWalk(away);
                    return;
                }
                abort(mc, Component.translatable("build.tntbedrock.standing", coords(step.pos())));
                return;
            }
            if (!hold(mc, player, step.item())) {
                abort(mc, Component.translatable("build.tntbedrock.missing",
                        Component.translatable(step.item().getDescriptionId())));
                return;
            }
            if (!player.getMainHandItem().is(step.item())) {
                return;
            }
        } else if (settled(level, step)) {
            advance();
            return;
        }

        if (phase == 0) {
            plan = makePlan(level, player, step, player.getEyePosition());
            if (plan != null) {
                aim(player, plan.target());
                stall = 0;
                phase = 1;
                return;
            }
            plan = null;
            BlockPos spot = spotFor(level, player, step);
            if (stall % 20 == 0) {
                }
            if (spot != null) {
                startWalk(spot);
                return;
            }
            if (jumpTicks <= 0 && player.onGround()) {
                mc.options.keyJump.setDown(true);
                jumpTicks = JUMP_TICKS;
            }
            return;
        }
        if (plan == null) {
            phase = 0;
            return;
        }

        BlockPos tp = plan.pos().relative(plan.face() == null ? Direction.UP : plan.face());
        if (insidePlayer(player, tp)) {
            mc.options.keyJump.setDown(false);
            jumpTicks = 0;
            if (++pushAway < 24) {
                return;
            }
            pushAway = 0;
            BlockPos away = freeSpot(level, player);
            if (away != null) {
                startWalk(away);
                return;
            }
            phase = 0;
            return;
        }
        pushAway = 0;
        BlockHitResult hit = plan.hit();
        if (hit == null || player.getEyePosition().distanceTo(plan.target()) > player.blockInteractionRange() + 0.5) {
            phase = 0;
            return;
        }
        mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        phase = 2;
        wait = WAIT;
    }

    private void startWalk(BlockPos pos) {
        walkTarget = pos;
        walkTicks = 0;
        stuckTicks = 0;
        lastHoriz = Double.MAX_VALUE;
    }

    private void walkTo(Minecraft mc, LocalPlayer player) {
        Vec3 target = Vec3.atBottomCenterOf(walkTarget);
        Vec3 delta = target.subtract(player.position());
        double horiz = Math.hypot(delta.x, delta.z);
        if (horiz < ARRIVE && Math.abs(delta.y) < 1.6) {
            arrive(mc, player);
            return;
        }
        if (++walkTicks > WALK_TIMEOUT) {
            badSpots.add(walkTarget);
            spotCache = null;
            spotCacheIndex = -1;
            walkTarget = null;
            release(mc);
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot(5.0F);
        if (player.getAbilities().flying) {
            Vec3 dir = delta.length() > 1.0E-4 ? delta.normalize() : Vec3.ZERO;
            player.setDeltaMovement(dir.scale(0.3));
            player.setYRot(yaw);
            player.setYHeadRot(yaw);
            return;
        }
        double step = Math.min(0.16, 0.09 + horiz * 0.05);
        Vec3 dir = new Vec3(delta.x, 0.0, delta.z).normalize().scale(step);
        player.setDeltaMovement(dir.x, player.getDeltaMovement().y, dir.z);
        if (horiz < lastHoriz - 0.02) {
            lastHoriz = horiz;
            stuckTicks = 0;
        } else if (++stuckTicks > 4 && player.onGround()) {
            stuckTicks = 0;
            player.setDeltaMovement(player.getDeltaMovement().x, 0.42, player.getDeltaMovement().z);
        }    }

    private void arrive(Minecraft mc, LocalPlayer player) {
        release(mc);
        walkTarget = null;
        walkTicks = 0;
        stuckTicks = 0;
        lastHoriz = Double.MAX_VALUE;
        phase = 0;
        plan = null;
        stall = 0;
    }

    private BlockPos spotFor(ClientLevel level, LocalPlayer player, Step step) {
        if (spotCacheIndex == index) {
            return spotCache;
        }
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int r = 1; r <= 4; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy = -1; dy <= 2; dy++) {
                        BlockPos pos = rig.bedrock.offset(dx, dy, dz);
                        if (badSpots.contains(pos) || !standable(level, pos) || onRig(pos.below())) {
                            continue;
                        }
                        Vec3 eye = Vec3.atBottomCenterOf(pos).add(0.0, 1.62, 0.0);
                        if (makePlan(level, player, step, eye) == null) {
                            continue;
                        }
                        double d = Vec3.atBottomCenterOf(pos).distanceTo(player.position());
                        if (d < bestD) {
                            bestD = d;
                            best = pos;
                        }
                    }
                }
            }
        }
        spotCacheIndex = index;
        spotCache = best;
        return best;
    }

    private BlockPos freeSpot(ClientLevel level, LocalPlayer player) {
        BlockPos base = player.blockPosition();
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (int r = 1; r <= 3; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy = -1; dy <= 1; dy++) {
                        BlockPos pos = base.offset(dx, dy, dz);
                        if (!standable(level, pos) || badSpots.contains(pos) || pos.equals(base) || onRig(pos.below())) {
                            continue;
                        }
                        if (blocksStep(pos)) {
                            continue;
                        }
                        double d = Vec3.atBottomCenterOf(pos).distanceTo(player.position());
                        if (d < bestD) {
                            bestD = d;
                            best = pos;
                        }
                    }
                }
            }
        }
        return best;
    }

    private boolean onRig(BlockPos pos) {
        for (Step s : steps) {
            if (s.pos().equals(pos)) {
                return true;
            }
        }
        return pos.equals(rig.bedrock);
    }

    private boolean blocksStep(BlockPos stand) {
        for (Step step : steps) {
            if (step.pos().getX() == stand.getX() && step.pos().getZ() == stand.getZ()
                    && (step.pos().getY() == stand.getY() || step.pos().getY() == stand.getY() + 1)) {
                return true;
            }
        }
        return false;
    }

    private static boolean standable(ClientLevel level, BlockPos pos) {
        BlockPos floor = pos.below();
        return level.getBlockState(pos).canBeReplaced()
                && level.getBlockState(pos.above()).canBeReplaced()
                && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    private void advance() {
        TntBedrockClient.LOG.info("step done {} -> {}", index, index + 1);
        index++;
        phase = 0;
        plan = null;
        tries = 0;
        stall = 0;
        spotCache = null;
        spotCacheIndex = -1;
    }

    private void finish(Minecraft mc) {
        builtRig = rig;
        active = null;
        release(mc);
        prepPiston(mc);
        if (ignite) {
            overlay(mc, Component.translatable("build.tntbedrock.done.ignited"));
        } else {
            overlay(mc, Component.translatable("build.tntbedrock.done"));
        }
    }

    private void abort(Minecraft mc, Component reason) {
        TntBedrockClient.LOG.info("abort at step {} phase {} reason {}", index, phase, reason.getString());
        active = null;
        release(mc);
        overlay(mc, Component.translatable("build.tntbedrock.abort", reason));
    }

    private static void release(Minecraft mc) {
        mc.options.keyUp.setDown(false);
        mc.options.keyJump.setDown(false);
        mc.options.keySprint.setDown(false);
        mc.options.keyShift.setDown(false);
    }

    private static void prepPiston(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        var inventory = player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (inventory.getItem(i).is(Items.PISTON) || inventory.getItem(i).is(Items.STICKY_PISTON)) {
                inventory.setSelectedSlot(i);
                return;
            }
        }
        if (!player.isCreative() || mc.gameMode == null) {
            return;
        }
        int slot = -1;
        for (int i = 0; i < 9; i++) {
            if (inventory.getItem(i).isEmpty()) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            slot = 0;
        }
        mc.gameMode.handleCreativeModeItemAdd(new ItemStack(Items.PISTON, 8), 36 + slot);
        inventory.setSelectedSlot(slot);
    }

    private static boolean settled(ClientLevel level, Step step) {
        BlockState state = level.getBlockState(step.pos());
        return switch (step.action()) {
            case PLACE -> state.getBlock() == step.block();
            case OPEN -> state.hasProperty(BlockStateProperties.OPEN) && state.getValue(BlockStateProperties.OPEN);
            case IGNITE -> state.hasProperty(BlockStateProperties.POWERED) && state.getValue(BlockStateProperties.POWERED);
        };
    }

    private static Plan makePlan(ClientLevel level, LocalPlayer player, Step step, Vec3 eye) {
        double reach = player.blockInteractionRange() + 0.5;
        if (step.action() != Action.PLACE) {
            Vec3 target = Vec3.atCenterOf(step.pos());
            if (eye.distanceTo(target) > reach) {
                return null;
            }
            BlockHitResult h = clipTo(level, player, eye, target, reach);
            if (h == null || !h.getBlockPos().equals(step.pos())) {
                return null;
            }
            return new Plan(target, step.pos(), null, h);
        }
        List<Direction> order = new ArrayList<>();
        order.add(step.dir());
        for (Direction d : Direction.values()) {
            if (d != step.dir()) {
                order.add(d);
            }
        }
        for (Direction d : order) {
            Plan plan = supportPlan(level, player, step.pos(), d, eye, reach);
            if (plan != null) {
                return plan;
            }
        }
        return null;
    }

    private static Plan supportPlan(ClientLevel level, LocalPlayer player, BlockPos pos, Direction dir, Vec3 eye, double reach) {
        BlockPos support = pos.relative(dir);
        BlockState state = level.getBlockState(support);
        Direction face = dir.getOpposite();
        if (state.isAir() || !state.isFaceSturdy(level, support, face)) {
            return null;
        }
        Vec3 point = Vec3.atCenterOf(support)
                .add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.4999));
        if (eye.distanceTo(point) > reach) {
            return null;
        }
        BlockHitResult hit = clipTo(level, player, eye, point, reach);
        if (hit == null || !hit.getBlockPos().equals(support) || hit.getDirection() != face) {
            return null;
        }
        return new Plan(point, support, face, hit);
    }

    private static boolean hits(ClientLevel level, LocalPlayer player, Vec3 eye, Vec3 target, double reach, BlockPos pos) {
        BlockHitResult hit = clipTo(level, player, eye, target, reach);
        return hit != null && hit.getBlockPos().equals(pos);
    }

    private static BlockHitResult clipTo(ClientLevel level, LocalPlayer player, Vec3 eye, Vec3 target, double reach) {
        Vec3 delta = target.subtract(eye);
        double len = delta.length();
        if (len < 1.0E-4) {
            return null;
        }
        Vec3 end = eye.add(delta.scale(Math.min(reach, len) / len));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    private static BlockHitResult look(Minecraft mc, LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        double reach = player.blockInteractionRange() + 0.5;
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(reach));
        BlockHitResult hit = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    private static void aim(LocalPlayer player, Vec3 target) {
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

    private static boolean insidePlayer(LocalPlayer player, BlockPos pos) {
        var bb = player.getBoundingBox();
        return bb.maxX > pos.getX() && bb.minX < pos.getX() + 1
                && bb.maxY > pos.getY() && bb.minY < pos.getY() + 1
                && bb.maxZ > pos.getZ() && bb.minZ < pos.getZ() + 1;
    }

    private boolean hold(Minecraft mc, LocalPlayer player, Item item) {
        var inventory = player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (inventory.getItem(i).is(item)) {
                inventory.setSelectedSlot(i);
                return true;
            }
        }
        if (!player.isCreative() || mc.gameMode == null) {
            return false;
        }
        for (int i = 9; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(item)) {
                return false;
            }
        }
        if (giveWait > 0) {
            return true;
        }
        int slot = -1;
        for (int i = 0; i < 9; i++) {
            if (inventory.getItem(i).isEmpty()) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            slot = 8;
        }
        mc.gameMode.handleCreativeModeItemAdd(new ItemStack(item, 2), 36 + slot);
        inventory.setSelectedSlot(slot);
        giveWait = 8;
        return true;
    }

    private static String coords(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static void overlay(Minecraft mc, Component text) {
        if (mc.gui != null && mc.gui.hud != null) {
            mc.gui.hud.setOverlayMessage(text, false);
            TntBedrockClient.quiet(80);
        }
    }
}
