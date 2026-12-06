package com.darkhunter.voxelshift.client.render;

import com.darkhunter.voxelshift.morph.SwarmForm;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class SwarmShapeTemplates {

    public static final int PART_BODY = 0;
    public static final int PART_LEFT = 1;
    public static final int PART_RIGHT = 2;
    public static final int PART_WHEEL_FL = 3;
    public static final int PART_WHEEL_FR = 4;
    public static final int PART_WHEEL_BL = 5;
    public static final int PART_WHEEL_BR = 6;

    public record TemplatePoint(
            float x, float y, float z,
            float size,
            float heightNorm,
            float seed,
            int partTag
    ) {}

    private static final Map<SwarmForm, List<TemplatePoint>> CACHE = new EnumMap<>(SwarmForm.class);

    public static List<TemplatePoint> getTemplate(SwarmForm form) {
        if (form == null || form == SwarmForm.HUMANOID) return List.of();
        return CACHE.computeIfAbsent(form, SwarmShapeTemplates::buildTemplate);
    }

    private static List<TemplatePoint> buildTemplate(SwarmForm form) {
        List<TemplatePoint> raw = switch (form) {
            case BOAT -> buildBoat();
            case MINECART -> buildMinecart();
            case ORB -> buildOrb();
            case CLIMBER -> buildClimber();
            case LAVA_RAFT -> buildLavaRaft();
            case SLED -> buildSled();
            case BLOCK_SQUEEZE -> buildBlockSqueeze();
            default -> buildOrb();
        };
        return finalizeTemplate(raw, SkinVoxelSampler.TARGET_VOXEL_COUNT);
    }

    private static List<TemplatePoint> buildBlockSqueeze() {
        List<TemplatePoint> pts = new ArrayList<>(1350);
        List<float[]> shell = SkinVoxelSampler.generateCubeShellCoords(
                SkinVoxelSampler.TARGET_VOXEL_COUNT, -0.43F, 0.02F, -0.43F, 0.43F, 0.88F, 0.43F);
        for (float[] c : shell) {
            add(pts, c[0], c[1], c[2], 0.056F, PART_BODY);
        }
        return pts;
    }

    private static void addBoxShell(
            List<TemplatePoint> pts,
            float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ,
            float step, float voxelSize, int partTag
    ) {
        int nx = Math.max(2, Math.round((maxX - minX) / step) + 1);
        int ny = Math.max(2, Math.round((maxY - minY) / step) + 1);
        int nz = Math.max(2, Math.round((maxZ - minZ) / step) + 1);
        for (int ix = 0; ix < nx; ix++) {
            float fx = ix / (float) (nx - 1);
            float x = Mth.lerp(fx, minX, maxX);
            for (int iy = 0; iy < ny; iy++) {
                float fy = iy / (float) (ny - 1);
                float y = Mth.lerp(fy, minY, maxY);
                for (int iz = 0; iz < nz; iz++) {
                    boolean onFace = ix == 0 || ix == nx - 1 || iy == 0 || iy == ny - 1 || iz == 0 || iz == nz - 1;
                    if (!onFace) continue;
                    float fz = iz / (float) (nz - 1);
                    float z = Mth.lerp(fz, minZ, maxZ);
                    add(pts, x, y, z, voxelSize, partTag);
                }
            }
        }
    }

    private static List<TemplatePoint> buildBoat() {
        List<TemplatePoint> pts = new ArrayList<>(1400);
        float px = 1.0F / 16.0F;

        addBoxShell(pts, -8 * px, 0.0F, -14 * px, 8 * px, 3 * px, 14 * px, 0.085F, 0.064F, PART_BODY);
        addBoxShell(pts, 7 * px, 3 * px, -14 * px, 9 * px, 9 * px, 14 * px, 0.085F, 0.064F, PART_BODY);
        addBoxShell(pts, -9 * px, 3 * px, -14 * px, -7 * px, 9 * px, 14 * px, 0.085F, 0.064F, PART_BODY);
        addBoxShell(pts, -8 * px, 3 * px, 12 * px, 8 * px, 9 * px, 14 * px, 0.085F, 0.064F, PART_BODY);
        addBoxShell(pts, -9 * px, 3 * px, -14 * px, 9 * px, 9 * px, -12 * px, 0.085F, 0.064F, PART_BODY);

        for (int side = -1; side <= 1; side += 2) {
            int tag = side > 0 ? PART_LEFT : PART_RIGHT;
            for (int k = 0; k < 14; k++) {
                float t = k / 13.0F;
                float ox = side * (7.0F * px + t * 13.0F * px);
                float oy = 9.0F * px - t * 5.0F * px;
                float oz = 1.0F * px;
                add(pts, ox, oy, oz, 0.052F, tag);
            }
            for (int b = 0; b < 4; b++) {
                for (int dz = -2; dz <= 2; dz++) {
                    add(pts, side * (20.0F * px + b * 1.1F * px), 4.0F * px - b * 0.65F * px, 1.0F * px + dz * 0.9F * px, 0.054F, tag);
                }
            }
        }
        return pts;
    }

    private static List<TemplatePoint> buildMinecart() {
        List<TemplatePoint> pts = new ArrayList<>(1300);
        float px = 1.0F / 16.0F;

        addBoxShell(pts, -8 * px, 0.0F, -10 * px, 8 * px, 2 * px, 10 * px, 0.076F, 0.062F, PART_BODY);
        addBoxShell(pts, -8 * px, 2 * px, -10 * px, -6 * px, 10 * px, 10 * px, 0.076F, 0.062F, PART_BODY);
        addBoxShell(pts, 6 * px, 2 * px, -10 * px, 8 * px, 10 * px, 10 * px, 0.076F, 0.062F, PART_BODY);
        addBoxShell(pts, -6 * px, 2 * px, -10 * px, 6 * px, 10 * px, -8 * px, 0.076F, 0.062F, PART_BODY);
        addBoxShell(pts, -6 * px, 2 * px, 8 * px, 6 * px, 10 * px, 10 * px, 0.076F, 0.062F, PART_BODY);
        return pts;
    }

    private static List<TemplatePoint> buildOrb() {
        int n = SkinVoxelSampler.TARGET_VOXEL_COUNT;
        List<TemplatePoint> pts = new ArrayList<>(n);
        float goldenAngle = 2.3999632F;
        float radius = 0.41F;
        for (int i = 0; i < n; i++) {
            float yUnit = 1.0F - (i / (float) (n - 1)) * 2.0F;
            float rRing = Mth.sqrt(Math.max(0.0F, 1.0F - yUnit * yUnit));
            float theta = goldenAngle * i;
            float x = Mth.cos(theta) * rRing * radius;
            float y = 0.44F + yUnit * radius;
            float z = Mth.sin(theta) * rRing * radius;
            add(pts, x, y, z, 0.078F, PART_BODY);
        }
        return pts;
    }

    private static List<TemplatePoint> buildClimber() {
        List<TemplatePoint> pts = new ArrayList<>(480);

        for (int ix = -2; ix <= 2; ix++) {
            for (int iy = 0; iy <= 2; iy++) {
                for (int iz = 0; iz <= 2; iz++) {
                    if (Math.abs(ix) == 2 && iy == 2 && iz == 2) continue;
                    add(pts, ix * 0.088F, 0.36F + iy * 0.088F, 0.26F + iz * 0.092F, 0.082F, PART_BODY);
                }
            }
        }

        add(pts, -0.095F, 0.34F, 0.52F, 0.068F, PART_BODY);
        add(pts, 0.095F, 0.34F, 0.52F, 0.068F, PART_BODY);

        for (int ix = -2; ix <= 2; ix++) {
            for (int iy = 0; iy <= 1; iy++) {
                for (int iz = -1; iz <= 2; iz++) {
                    add(pts, ix * 0.085F, 0.37F + iy * 0.095F, iz * 0.095F, 0.084F, PART_BODY);
                }
            }
        }

        for (int ix = -3; ix <= 3; ix++) {
            for (int iy = -2; iy <= 2; iy++) {
                for (int iz = -3; iz <= 3; iz++) {
                    float nx = ix / 3.0F;
                    float ny = iy / 2.2F;
                    float nz = iz / 3.2F;
                    float r2 = nx * nx + ny * ny + nz * nz;
                    if (r2 <= 1.05F && r2 >= 0.42F) {
                        add(pts, ix * 0.096F, 0.52F + iy * 0.092F, -0.44F + iz * 0.100F, 0.088F, PART_BODY);
                    }
                }
            }
        }

        float[] legAngles = { 0.72F, 0.26F, -0.24F, -0.74F };
        float[] legSocketsZ = { 0.20F, 0.09F, -0.02F, -0.13F };
        for (int pair = 0; pair < 4; pair++) {
            float yawSweep = legAngles[pair];
            float socketZ = legSocketsZ[pair];
            float cosA = Mth.cos(yawSweep);
            float sinA = Mth.sin(yawSweep);
            for (int side = -1; side <= 1; side += 2) {
                int tag = side > 0 ? PART_LEFT : PART_RIGHT;

                for (int seg = 1; seg <= 10; seg++) {
                    float f = seg / 10.0F;
                    float reach = 0.18F + f * 0.72F;
                    float archY = f < 0.45F
                            ? (0.44F + (f / 0.45F) * 0.34F)
                            : (0.78F - ((f - 0.45F) / 0.55F) * 0.72F);
                    float lx = side * (reach * cosA);
                    float lz = socketZ + reach * sinA;
                    add(pts, lx, Math.max(0.05F, archY), lz, 0.072F, tag);
                }
            }
        }
        return pts;
    }

    private static List<TemplatePoint> buildLavaRaft() {
        List<TemplatePoint> pts = new ArrayList<>(1300);
        float px = 1.0F / 16.0F;

        addBoxShell(pts, -10 * px, 2 * px, -14 * px, 10 * px, 6 * px, 14 * px, 0.088F, 0.066F, PART_BODY);
        addBoxShell(pts, -8 * px, 0.0F, -10 * px, 8 * px, 2 * px, -7 * px, 0.090F, 0.064F, PART_BODY);
        addBoxShell(pts, -8 * px, 0.0F, 7 * px, 8 * px, 2 * px, 10 * px, 0.090F, 0.064F, PART_BODY);

        for (int side = -1; side <= 1; side += 2) {
            int tag = side > 0 ? PART_LEFT : PART_RIGHT;
            for (int k = 0; k < 12; k++) {
                float t = k / 11.0F;
                add(pts, side * (8.5F * px + t * 11.5F * px), 6.5F * px - t * 4.0F * px, 1.0F * px, 0.054F, tag);
            }
            for (int b = 0; b < 3; b++) {
                for (int dz = -2; dz <= 2; dz++) {
                    add(pts, side * (20.0F * px + b * 1.1F * px), 2.5F * px - b * 0.5F * px, 1.0F * px + dz * 0.9F * px, 0.056F, tag);
                }
            }
        }
        return pts;
    }

    private static List<TemplatePoint> buildSled() {
        List<TemplatePoint> pts = new ArrayList<>(480);
        for (int side = -1; side <= 1; side += 2) {
            float sx = side * 0.42F;
            for (int iz = -6; iz <= 7; iz++) {
                float z = iz * 0.115F;
                float curlY = iz >= 5 ? ((iz - 4) * (iz - 4) * 0.055F) : 0.0F;
                add(pts, sx, 0.08F + curlY, z, 0.086F, PART_BODY);
                if (iz == -4 || iz == 0 || iz == 3) {
                    add(pts, sx, 0.19F, z, 0.082F, PART_BODY);
                }
            }
        }
        for (int iz = -5; iz <= 5; iz++) {
            float z = iz * 0.12F;
            for (int ix = -3; ix <= 3; ix++) {
                add(pts, ix * 0.13F, 0.28F, z, 0.090F, PART_BODY);
            }
            add(pts, -0.45F, 0.40F, z, 0.088F, PART_BODY);
            add(pts, 0.45F, 0.40F, z, 0.088F, PART_BODY);
        }
        for (int ix = -3; ix <= 3; ix++) {
            add(pts, ix * 0.14F, 0.50F, -0.60F, 0.090F, PART_BODY);
            add(pts, ix * 0.14F, 0.62F, -0.64F, 0.090F, PART_BODY);
        }

        for (int side = -1; side <= 1; side += 2) {
            int tag = side > 0 ? PART_LEFT : PART_RIGHT;
            for (int k = 0; k < 7; k++) {
                float t = k / 6.0F;
                add(pts, side * (0.48F + t * 0.16F), 0.52F - t * 0.40F, 0.12F - t * 0.36F, 0.066F, tag);
            }
        }
        return pts;
    }

    private static void add(List<TemplatePoint> list, float x, float y, float z, float size, int partTag) {
        float seed = SkinVoxelSampler.hash01(x * 41.3F + y * 87.9F + z * 59.1F + partTag * 13.7F);
        list.add(new TemplatePoint(x, y, z, size * 1.18F, 0.5F, seed, partTag));
    }

    private static List<TemplatePoint> finalizeTemplate(List<TemplatePoint> raw, int targetCount) {
        if (raw.isEmpty()) return List.of();
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (TemplatePoint p : raw) {
            if (p.y() < minY) minY = p.y();
            if (p.y() > maxY) maxY = p.y();
        }
        float span = Math.max(0.05F, maxY - minY);

        List<TemplatePoint> normalized = new ArrayList<>(raw.size());
        for (TemplatePoint p : raw) {
            float hn = Mth.clamp((p.y() - minY) / span, 0.0F, 1.0F);
            normalized.add(new TemplatePoint(p.x(), p.y(), p.z(), p.size(), hn, p.seed(), p.partTag()));
        }

        normalized.sort(Comparator.comparingDouble(TemplatePoint::y));

        if (normalized.size() == targetCount) return normalized;
        List<TemplatePoint> out = new ArrayList<>(targetCount);
        for (int i = 0; i < targetCount; i++) {
            int idx = (int) ((long) i * normalized.size() / targetCount);
            out.add(normalized.get(Math.min(idx, normalized.size() - 1)));
        }
        return out;
    }
}
