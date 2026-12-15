package com.tntbedrock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class Rig {
    public final BlockPos bedrock;
    public final Direction side;
    public final BlockPos piston;
    public final BlockPos tnt1;
    public final BlockPos obsidian;
    public final BlockPos cobble;
    public final BlockPos tnt2;
    public final BlockPos trapdoor;
    public final BlockPos lever;

    private Rig(BlockPos bedrock, Direction side) {
        this.bedrock = bedrock;
        this.side = side;
        this.piston = bedrock.above();
        this.tnt1 = bedrock.above(2);
        this.obsidian = bedrock.relative(side).above();
        this.cobble = this.obsidian.above();
        this.tnt2 = this.cobble.above();
        this.trapdoor = this.obsidian.relative(side);
        this.lever = this.cobble.relative(side);
    }

    public static Rig of(BlockPos bedrock, Direction side) {
        return new Rig(bedrock, side);
    }

    public static Direction sideOf(BlockPos bedrock, Vec3 playerPos) {
        double dx = playerPos.x - (bedrock.getX() + 0.5);
        double dz = playerPos.z - (bedrock.getZ() + 0.5);
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        }
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }

    public Vec3 faceCenter(BlockPos pos, Direction face) {
        return Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.4999));
    }

    public Vec3 aimPoint() {
        return Vec3.atCenterOf(this.obsidian)
                .add(Vec3.atLowerCornerOf(this.side.getUnitVec3i()).scale(0.4999))
                .add(0.0, 0.30, 0.0);
    }
}
