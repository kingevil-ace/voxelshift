package com.darkhunter.voxelshift.client.render;

public final class VoxelPoint {
    public static final int PART_GENERIC   = -1;
    public static final int PART_HEAD      = 0;
    public static final int PART_TORSO     = 1;
    public static final int PART_RIGHT_ARM = 2;
    public static final int PART_LEFT_ARM  = 3;
    public static final int PART_RIGHT_LEG = 4;
    public static final int PART_LEFT_LEG  = 5;

    public final float x;
    public final float y;
    public final float z;
    public final int argb;
    public final float size;
    public final float heightNorm;
    public final float seed;
    public final int partId;

    public VoxelPoint(float x, float y, float z, int argb, float size, float heightNorm, float seed) {
        this(x, y, z, argb, size, heightNorm, seed, PART_GENERIC);
    }

    public VoxelPoint(float x, float y, float z, int argb, float size, float heightNorm, float seed, int partId) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.argb = argb;
        this.size = size;
        this.heightNorm = heightNorm;
        this.seed = seed;
        this.partId = partId;
    }

    public static int lerpArgb(int c0, int c1, float t) {
        if (t <= 0.0F) return c0;
        if (t >= 1.0F) return c1;
        int a0 = (c0 >>> 24) & 0xFF, r0 = (c0 >>> 16) & 0xFF, g0 = (c0 >>> 8) & 0xFF, b0 = c0 & 0xFF;
        int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >>> 16) & 0xFF, g1 = (c1 >>> 8) & 0xFF, b1 = c1 & 0xFF;
        int a = (int) (a0 + (a1 - a0) * t);
        int r = (int) (r0 + (r1 - r0) * t);
        int g = (int) (g0 + (g1 - g0) * t);
        int b = (int) (b0 + (b1 - b0) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
