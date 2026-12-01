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

    private static List<TemplatePoint> buildBoat() {
        List<TemplatePoint> pts = new ArrayList<>(1320);

        for (int iz = -10; iz <= 10; iz++) {
            float z = iz * 0.075F;
            float halfW = boatHalfWidth(z) - 0.06F;
            int cols = Math.max(4, (int) (halfW * 2 / 0.075F));
            for (int ix = 0; ix < cols; ix++) {
                float fx = cols == 1 ? 0.0F : ((ix / (float) (cols - 1)) * 2.0F - 1.0F);
                add(pts, fx * halfW, 0.07F, z, 0.068F, PART_BODY);
            }
        }

        for (int row = 0; row < 5; row++) {
            float y = 0.14F + row * 0.095F;
            float flare = 1.0F + row * 0.032F;
            for (int iz = -10; iz <= 10; iz++) {
                float z = iz * 0.075F;
                float hw = boatHalfWidth(z) * flare;
                add(pts, -hw, y, z, 0.070F, PART_BODY);
                add(pts, hw, y, z, 0.070F, PART_BODY);
                if (row == 4) {
                    add(pts, -(hw - 0.06F), y + 0.02F, z, 0.066F, PART_BODY);
                    add(pts, (hw - 0.06F), y + 0.02F, z, 0.066F, PART_BODY);
                }
            }
            float sternW = boatHalfWidth(-0.75F) * flare;
            float bowW = boatHalfWidth(0.75F) * flare;
            for (int ix = -6; ix <= 6; ix++) {
                add(pts, (ix / 6.0F) * sternW, y, -0.76F, 0.070F, PART_BODY);
                add(pts, (ix / 6.0F) * bowW, y, 0.77F, 0.070F, PART_BODY);
            }
        }

        for (int ix = -5; ix <= 5; ix++) {
            add(pts, ix * 0.088F, 0.28F, -0.18F, 0.066F, PART_BODY);
            add(pts, ix * 0.088F, 0.28F, -0.08F, 0.066F, PART_BODY);
            add(pts, ix * 0.082F, 0.28F, 0.34F, 0.066F, PART_BODY);
        }

        for (int side = -1; side <= 1; side += 2) {
            int tag = side > 0 ? PART_LEFT : PART_RIGHT;
            for (int k = 0; k < 14; k++) {
                float t = k / 13.0F;
                float ox = side * (0.42F + t * 0.84F);
                float oy = 0.56F - t * 0.34F;
                float oz = 0.06F;
                add(pts, ox, oy, oz, 0.056F, tag);
            }
            for (int b = 0; b < 4; b++) {
                for (int dz = -2; dz <= 2; dz++) {
                    add(pts, side * (1.26F + b * 0.065F), 0.22F - b * 0.042F, 0.06F + dz * 0.052F, 0.058F, tag);
                }
            }
        }
        return pts;
    }

    private static float boatHalfWidth(float z) {
        float absZ = Math.abs(z);
        if (absZ > 0.66F) return 0.44F;
        if (absZ > 0.52F) return 0.54F;
        return 0.60F;
    }

    private static List<TemplatePoint> buildMinecart() {
        List<TemplatePoint> pts = new ArrayList<>(480);

        float[][] wheelCenters = {
                {-0.40F, 0.14F, 0.34F, PART_WHEEL_FL},
                {0.40F, 0.14F, 0.34F, PART_WHEEL_FR},
                {-0.40F, 0.14F, -0.34F, PART_WHEEL_BL},
                {0.40F, 0.14F, -0.34F, PART_WHEEL_BR}
        };
        for (float[] wc : wheelCenters) {
            int tag = (int) wc[3];
            for (int a = 0; a < 10; a++) {
                float ang = a * (Mth.TWO_PI / 10.0F);
                add(pts, wc[0], wc[1] + Mth.sin(ang) * 0.115F, wc[2] + Mth.cos(ang) * 0.115F, 0.068F, tag);
            }

            add(pts, wc[0], wc[1], wc[2], 0.066F, tag);
            add(pts, wc[0], wc[1] + 0.06F, wc[2], 0.056F, tag);
            add(pts, wc[0], wc[1] - 0.06F, wc[2], 0.056F, tag);
        }

        for (int ix = -3; ix <= 3; ix++) {
            for (int iz = -4; iz <= 4; iz++) {
                add(pts, ix * 0.13F, 0.24F, iz * 0.125F, 0.090F, PART_BODY);
            }
        }

        for (int row = 0; row < 4; row++) {
            float y = 0.35F + row * 0.12F;
            for (int iz = -4; iz <= 4; iz++) {
                add(pts, -0.46F, y, iz * 0.13F, 0.092F, PART_BODY);
                add(pts, 0.46F, y, iz * 0.13F, 0.092F, PART_BODY);
            }
            for (int ix = -3; ix <= 3; ix++) {
                add(pts, ix * 0.135F, y, -0.55F, 0.092F, PART_BODY);
                add(pts, ix * 0.135F, y, 0.55F, 0.092F, PART_BODY);
            }
        }

        for (int iz = -4; iz <= 4; iz++) {
            add(pts, -0.48F, 0.80F, iz * 0.13F, 0.092F, PART_BODY);
            add(pts, 0.48F, 0.80F, iz * 0.13F, 0.092F, PART_BODY);
        }
        for (int ix = -3; ix <= 3; ix++) {
            add(pts, ix * 0.135F, 0.80F, -0.57F, 0.092F, PART_BODY);
            add(pts, ix * 0.135F, 0.80F, 0.57F, 0.092F, PART_BODY);
        }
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
        List<TemplatePoint> pts = new ArrayList<>(480);
        for (int side = -1; side <= 1; side += 2) {
            for (int iz = -6; iz <= 6; iz++) {
                float z = iz * 0.12F;
                float px = side * 0.52F;
                add(pts, px - 0.10F, 0.10F, z, 0.094F, PART_BODY);
                add(pts, px + 0.10F, 0.10F, z, 0.094F, PART_BODY);
                add(pts, px - 0.10F, 0.24F, z, 0.092F, PART_BODY);
                add(pts, px + 0.10F, 0.24F, z, 0.092F, PART_BODY);
                add(pts, px, 0.36F, z, 0.090F, PART_BODY);
            }
        }
        for (int iz = -5; iz <= 5; iz++) {
            for (int ix = -3; ix <= 3; ix++) {
                add(pts, ix * 0.13F, 0.28F, iz * 0.13F, 0.090F, PART_BODY);
            }
        }
        float[][] posts = {{-0.54F, -0.64F}, {0.54F, -0.64F}, {-0.54F, 0.64F}, {0.54F, 0.64F}};
        for (float[] p : posts) {
            for (int h = 0; h < 3; h++) {
                add(pts, p[0], 0.44F + h * 0.11F, p[1], 0.088F, PART_BODY);
            }
        }

        for (int side = -1; side <= 1; side += 2) {
            int tag = side > 0 ? PART_LEFT : PART_RIGHT;
            for (int k = 0; k < 8; k++) {
                float t = k / 7.0F;
                add(pts, side * (0.48F + t * 0.68F), 0.48F - t * 0.26F, 0.06F, 0.072F, tag);
            }
            for (int dz = -1; dz <= 1; dz++) {
                add(pts, side * 1.20F, 0.19F, 0.06F + dz * 0.08F, 0.078F, tag);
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
