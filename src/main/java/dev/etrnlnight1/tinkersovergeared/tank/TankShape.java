package dev.etrnlnight1.tinkersovergeared.tank;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;

/** Immutable local coordinates within a rectangular fuel tank. X/Z increase east/south. */
public record TankShape(int width, int height, int depth, int x, int y, int z) {
    public static final int MAX_SIDE = 3;
    public static final int MAX_HEIGHT = 32;
    public static final TankShape SINGLE = new TankShape(1, 1, 1, 0, 0, 0);
    private static final String KEY = "tinkers_overgeared:connected_tank";

    public int area() {
        return width * depth;
    }

    public int size() {
        return area() * height;
    }

    public BlockPos origin(BlockPos pos) {
        return pos.offset(-x, -y, -z);
    }

    public boolean outside(Direction face) {
        return switch (face) {
            case NORTH -> z == 0;
            case SOUTH -> z == depth - 1;
            case WEST -> x == 0;
            case EAST -> x == width - 1;
            case UP -> y == height - 1;
            case DOWN -> y == 0;
        };
    }

    public void write(CompoundTag tag) {
        tag.putIntArray(KEY, new int[]{ width, height, depth, x, y, z });
    }

    public static TankShape read(CompoundTag tag) {
        int[] a = tag.getIntArray(KEY);
        if (a.length != 6 || a[0] < 1 || a[0] > MAX_SIDE || a[2] < 1 || a[2] > MAX_SIDE
                || a[1] < 1 || a[1] > MAX_HEIGHT) return SINGLE;
        for (int i = 0; i < 3; i++) {
            if (a[i + 3] < 0 || a[i + 3] >= a[i]) return SINGLE;
        }
        return new TankShape(a[0], a[1], a[2], a[3], a[4], a[5]);
    }
}
