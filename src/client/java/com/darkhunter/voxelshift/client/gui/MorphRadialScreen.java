package com.darkhunter.voxelshift.client.gui;

import com.darkhunter.voxelshift.client.mixin.GuiGraphicsExtractorAccessor;
import com.darkhunter.voxelshift.client.mixin.KeyMappingAccessor;
import com.darkhunter.voxelshift.client.network.ClientMorphBridge;
import com.darkhunter.voxelshift.client.render.PlayerDisguiseSkinCache;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.MorphPresetManager;
import com.darkhunter.voxelshift.network.MorphActionPayload;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class MorphRadialScreen extends Screen {
    private enum SliceKind { BLOCK, MOB, PACK, PLAYER, PRESET }
    private record Slice(String key, SliceKind kind, Block block, EntityType<?> mob, String packId, MorphPresetManager.MorphPreset preset, String label, ItemStack icon) {}
    private record PillRect(int id, int x, int y, int w, int h, String label, boolean active) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private static final int MAX_ANIM_SLOTS = 12;
    private static final Block[] CURATED_RANDOM_BLOCKS = {
            Blocks.OAK_LOG, Blocks.GRASS_BLOCK, Blocks.CHEST, Blocks.CRAFTING_TABLE, Blocks.LANTERN,
            Blocks.SOUL_LANTERN, Blocks.TNT, Blocks.BOOKSHELF, Blocks.DIAMOND_ORE, Blocks.HAY_BLOCK,
            Blocks.MELON, Blocks.CARVED_PUMPKIN, Blocks.FURNACE, Blocks.BARREL, Blocks.FLOWER_POT,
            Blocks.BELL, Blocks.AMETHYST_BLOCK, Blocks.SHROOMLIGHT, Blocks.CAKE, Blocks.ENCHANTING_TABLE,
            Blocks.JUKEBOX, Blocks.ANVIL, Blocks.BEACON, Blocks.END_ROD, Blocks.TORCH
    };

    private static int persistedPage = 0;

    private final List<Slice> allEntries = new ArrayList<>();
    private final List<Slice> pageSlices = new ArrayList<>();
    private final List<PillRect> bottomPills = new ArrayList<>();
    private final float[] sliceHoverAnim = new float[MAX_ANIM_SLOTS];
    private float centerHoverAnim = 0.0F;

    private boolean isRandomMixMode = false;
    private int currentPage = 0;
    private int totalPages = 1;
    private int hoveredSlice = -1;
    private int lastHoveredSlice = -1;
    private int hoveredPillId = Integer.MIN_VALUE;
    private int lastHoveredPillId = Integer.MIN_VALUE;
    private long lastFrameNanos = 0L;

    public MorphRadialScreen() {
        super(Component.literal("VoxelShift Quick Wheel"));
        reloadAllEntries(false);
    }

    public boolean isRandomMixMode() { return isRandomMixMode; }
    public int getCurrentPage() { return currentPage; }
    public int getTotalPages() { return totalPages; }
    public int getActiveSliceCount() { return pageSlices.size(); }

    public int getSlicesPerPage() {
        int val = VoxelShiftConfig.get().radialSlicesPerPage;
        return val <= 8 ? 8 : 12;
    }

    public void reloadAllEntries(boolean forceReshuffleRandom) {
        allEntries.clear();
        VoxelShiftConfig cfg = VoxelShiftConfig.get();

        if (!cfg.favorites.isEmpty()) {
            isRandomMixMode = false;
            for (String key : cfg.favorites) {
                Slice s = resolveSlice(key);
                if (s != null) allEntries.add(s);
            }
        }

        if (allEntries.isEmpty()) {

            isRandomMixMode = true;
            buildRandomMix(allEntries, new Random(System.nanoTime() ^ (forceReshuffleRandom ? 0x5A5A5A5AL : 0L)));
            currentPage = 0;
            totalPages = 1;
        } else {
            int perPage = getSlicesPerPage();
            totalPages = Math.max(1, (allEntries.size() + perPage - 1) / perPage);
            currentPage = Mth.clamp(persistedPage, 0, totalPages - 1);
        }

        rebuildCurrentPageSlices();
    }

    private static boolean isSliceUnlocked(Slice s) {
        if (s == null) return true;
        if (s.kind == SliceKind.BLOCK || s.kind == SliceKind.PLAYER) return true;
        Minecraft mc = Minecraft.getInstance();
        boolean creative = mc != null && mc.player != null && mc.player.isCreative();
        if (creative || MorphCatalogScreen.isMultiplayerServerClient(mc) || ClientMorphBridge.isLocalMode()) {
            return true;
        }
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        if (!cfg.survivalUnlockMode) return true;
        if (s.kind == SliceKind.MOB && s.mob != null) {
            return cfg.isUnlocked("mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(s.mob));
        }
        if (s.kind == SliceKind.PACK && s.packId != null) {
            MorphPackRegistry.MorphPack pk = MorphPackRegistry.get(s.packId);
            if (pk == null) return true;
            return cfg.isUnlocked("pack:" + pk.id())
                    || cfg.isUnlocked("mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(pk.baseEntity()));
        }
        if (s.kind == SliceKind.PRESET && s.preset != null) {
            MorphPresetManager.MorphPreset pr = s.preset;
            if (pr.mode() == com.darkhunter.voxelshift.morph.MorphMode.BLOCK
                    || pr.mode() == com.darkhunter.voxelshift.morph.MorphMode.PLAYER
                    || pr.mode() == com.darkhunter.voxelshift.morph.MorphMode.HUMAN
                    || pr.mode() == com.darkhunter.voxelshift.morph.MorphMode.SWARM
                    || pr.mode() == com.darkhunter.voxelshift.morph.MorphMode.CUBE) {
                return true;
            }
            if (pr.isChimera()) {
                com.darkhunter.voxelshift.morph.ChimeraSpec ch = com.darkhunter.voxelshift.morph.ChimeraSpec.decode(pr.chimeraSpec);
                if (ch != null) {
                    Identifier[] donors = {
                            ch.bodyId(), ch.headId(), ch.armsId(), ch.legsId(), ch.wingsId(),
                            ch.primarySkillId(), ch.secondarySkillId(), ch.passiveDonorId()
                    };
                    for (Identifier id : donors) {
                        if (id != null && !cfg.isUnlocked("mob:" + id)) return false;
                    }
                }
                return true;
            }
            if (pr.isPack()) {
                MorphPackRegistry.MorphPack pk = MorphPackRegistry.get(pr.targetId.substring(5));
                return pk == null || cfg.isUnlocked("pack:" + pk.id())
                        || cfg.isUnlocked("mob:" + BuiltInRegistries.ENTITY_TYPE.getKey(pk.baseEntity()));
            }
            return cfg.isUnlocked("mob:" + pr.targetId);
        }
        return true;
    }

    private static void buildRandomMix(List<Slice> out, Random rng) {
        out.clear();

        List<EntityType<?>> mobs = new ArrayList<>();
        for (EntityType<?> t : MobProfileRegistry.getAllMorphableCreatures()) {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(t);
            Slice cand = new Slice("mob:" + id, SliceKind.MOB, null, t, null, null,
                    t.getDescription().getString(), MorphCatalogScreen.resolveMobIcon(t));
            if (isSliceUnlocked(cand)) mobs.add(t);
        }
        Collections.shuffle(mobs, rng);
        for (int i = 0; i < Math.min(3, mobs.size()); i++) {
            EntityType<?> t = mobs.get(i);
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(t);
            out.add(new Slice("mob:" + id, SliceKind.MOB, null, t, null, null,
                    t.getDescription().getString(), MorphCatalogScreen.resolveMobIcon(t)));
        }

        List<MorphPackRegistry.MorphPack> packs = new ArrayList<>();
        for (MorphPackRegistry.MorphPack pk : MorphPackRegistry.getAll()) {
            Slice cand = new Slice("pack:" + pk.id(), SliceKind.PACK, null, pk.baseEntity(), pk.id(), null,
                    pk.displayName(), new ItemStack(pk.iconItem()));
            if (isSliceUnlocked(cand)) packs.add(pk);
        }
        Collections.shuffle(packs, rng);
        for (int i = 0; i < Math.min(2, packs.size()); i++) {
            MorphPackRegistry.MorphPack pk = packs.get(i);
            out.add(new Slice("pack:" + pk.id(), SliceKind.PACK, null, pk.baseEntity(), pk.id(), null,
                    pk.displayName(), new ItemStack(pk.iconItem())));
        }

        int needBlocks = Math.max(3, 8 - out.size());
        List<Block> blocks = new ArrayList<>();
        Collections.addAll(blocks, CURATED_RANDOM_BLOCKS);
        Collections.shuffle(blocks, rng);
        for (int i = 0; i < Math.min(needBlocks, blocks.size()) && out.size() < 8; i++) {
            Block b = blocks.get(i);
            Identifier id = BuiltInRegistries.BLOCK.getKey(b);
            out.add(new Slice("block:" + id, SliceKind.BLOCK, b, null, null, null,
                    b.getName().getString(), MorphCatalogScreen.resolveBlockIcon(b)));
        }
        Collections.shuffle(out, rng);
    }

    private void rebuildCurrentPageSlices() {
        pageSlices.clear();
        int perPage = isRandomMixMode ? 8 : getSlicesPerPage();
        totalPages = Math.max(1, (allEntries.size() + perPage - 1) / perPage);
        currentPage = Mth.clamp(currentPage, 0, totalPages - 1);
        if (!isRandomMixMode) persistedPage = currentPage;

        int start = currentPage * perPage;
        int end = Math.min(allEntries.size(), start + perPage);
        for (int i = start; i < end; i++) {
            pageSlices.add(allEntries.get(i));
        }
        for (int i = 0; i < sliceHoverAnim.length; i++) {
            sliceHoverAnim[i] = 0.0F;
        }
        lastHoveredSlice = -1;
    }

    public void setPage(int pageIndex) {
        if (isRandomMixMode) {
            reloadAllEntries(true);
            playClick(1.35F);
            return;
        }
        if (totalPages <= 1) return;
        int clamped = Math.floorMod(pageIndex, totalPages);
        if (clamped != currentPage) {
            currentPage = clamped;
            rebuildCurrentPageSlices();
            playClick(1.22F + clamped * 0.05F);
        }
    }

    public void toggleSplitDensity() {
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        cfg.radialSlicesPerPage = (getSlicesPerPage() == 12) ? 8 : 12;
        VoxelShiftConfig.save();
        rebuildCurrentPageSlices();
        playClick(1.40F);
    }

    private static void playClick(float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.55F));
        }
    }

    private static Slice resolveSlice(String key) {
        if (key == null) return null;
        if (key.startsWith("block:")) {
            Identifier id = Identifier.tryParse(key.substring(6));
            if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) {
                Block b = BuiltInRegistries.BLOCK.getValue(id);
                if (b != Blocks.AIR) {
                    return new Slice(key, SliceKind.BLOCK, b, null, null, null, b.getName().getString(), MorphCatalogScreen.resolveBlockIcon(b));
                }
            }
        } else if (key.startsWith("mob:")) {
            Identifier id = Identifier.tryParse(key.substring(4));
            if (id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id)) {
                EntityType<?> t = BuiltInRegistries.ENTITY_TYPE.getValue(id);
                return new Slice(key, SliceKind.MOB, null, t, null, null, t.getDescription().getString(), MorphCatalogScreen.resolveMobIcon(t));
            }
        } else if (key.startsWith("pack:")) {
            MorphPackRegistry.MorphPack pack = MorphPackRegistry.get(key.substring(5));
            if (pack != null) {
                return new Slice(key, SliceKind.PACK, null, pack.baseEntity(), pack.id(), null, pack.displayName(), new ItemStack(pack.iconItem()));
            }
        } else if (key.startsWith("player:")) {
            String pname = key.substring(7).trim();
            if (!pname.isEmpty()) {
                return new Slice(key, SliceKind.PLAYER, null, null, pname, null, pname, PlayerDisguiseSkinCache.createPlayerHeadIcon(pname));
            }
        } else if (key.startsWith("preset:")) {
            MorphPresetManager.MorphPreset pr = MorphPresetManager.getById(key.substring(7));
            if (pr != null) {
                return new Slice(key, SliceKind.PRESET, null, null, pr.id, pr, pr.name, MorphCatalogScreen.resolvePresetIcon(pr));
            }
        }
        return null;
    }

    public void syncMovementKeys() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null || mc.options == null) return;
        KeyMapping[] moveKeys = {
                mc.options.keyUp,
                mc.options.keyDown,
                mc.options.keyLeft,
                mc.options.keyRight,
                mc.options.keyJump,
                mc.options.keyShift,
                mc.options.keySprint
        };
        for (KeyMapping km : moveKeys) {
            if (km == null) continue;
            InputConstants.Key k = ((KeyMappingAccessor) km).voxelshift$getKey();
            if (k != null && k.getType() == InputConstants.Type.KEYSYM && k.getValue() != InputConstants.UNKNOWN.getValue()) {
                km.setDown(InputConstants.isKeyDown(mc.getWindow(), k.getValue()));
            }
        }
    }

    @Override
    protected void init() {
        super.init();
        lastFrameNanos = System.nanoTime();
        syncMovementKeys();
    }

    @Override
    public void tick() {
        super.tick();
        syncMovementKeys();
    }

    @Override
    public void removed() {
        super.removed();
        syncMovementKeys();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {

    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        syncMovementKeys();

        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0.016F : Mth.clamp((now - lastFrameNanos) / 1_000_000_000.0F, 0.001F, 0.05F);
        lastFrameNanos = now;
        float smooth = Math.min(1.0F, dt * 18.0F);

        int n = pageSlices.size();
        boolean dense = n > 8;
        int cx = this.width / 2;

        int titleY = 6;
        int pillY = 20;
        int pillH = 14;
        int topLimit = pillY + pillH + 5;
        int bottomLimit = this.height - 42;
        int availH = Math.max(114, bottomLimit - topLimit);
        int cy = topLimit + availH / 2;

        float maxFitOuterR = availH * 0.5F - 9.0F;
        float outerR = Math.min(dense ? 98.0F : 90.0F, Math.max(54.0F, maxFitOuterR));
        float maxHoverOuterR = outerR + 8.5F;
        float innerR = Math.max(19.0F, outerR * (dense ? 0.28F : 0.30F));

        bottomPills.clear();
        if (isRandomMixMode) {
            String shLabel = "§e↻ Random Mix";
            int pw = this.font.width(shLabel) + 12;
            bottomPills.add(new PillRect(-100, cx - pw / 2, pillY, pw, pillH, shLabel, false));
        } else {
            List<String> labels = new ArrayList<>();
            List<Integer> ids = new ArrayList<>();
            List<Boolean> actives = new ArrayList<>();
            if (totalPages > 1) {
                for (int p = 0; p < totalPages; p++) {
                    labels.add((p == currentPage ? "§b§l" : "§7") + (p + 1));
                    ids.add(p);
                    actives.add(p == currentPage);
                }
            }
            if (allEntries.size() > 8) {
                labels.add("§d" + getSlicesPerPage() + "✦");
                ids.add(-200);
                actives.add(false);
            }
            if (!labels.isEmpty()) {
                int gap = 3;
                int totalW = 0;
                int[] widths = new int[labels.size()];
                for (int i = 0; i < labels.size(); i++) {
                    widths[i] = Math.max(18, this.font.width(labels.get(i)) + 10);
                    totalW += widths[i] + (i > 0 ? gap : 0);
                }
                int px = cx - totalW / 2;
                for (int i = 0; i < labels.size(); i++) {
                    bottomPills.add(new PillRect(ids.get(i), px, pillY, widths[i], pillH, labels.get(i), actives.get(i)));
                    px += widths[i] + gap;
                }
            }
        }

        hoveredPillId = Integer.MIN_VALUE;
        for (PillRect pill : bottomPills) {
            if (pill.contains(mouseX, mouseY)) {
                hoveredPillId = pill.id();
                break;
            }
        }
        if (hoveredPillId != lastHoveredPillId) {
            if (hoveredPillId != Integer.MIN_VALUE) {
                playClick(1.30F);
            }
            lastHoveredPillId = hoveredPillId;
        }

        double dx = mouseX - cx;
        double dy = mouseY - cy;
        double dist = Math.hypot(dx, dy);

        int newHover = -1;
        if (hoveredPillId == Integer.MIN_VALUE) {
            if (dist <= innerR + 2.0) {
                newHover = -2;
            } else if (n > 0 && dist <= maxHoverOuterR + 18.0) {
                double angle = Math.atan2(dy, dx);
                if (angle < 0) angle += Math.PI * 2.0;
                double shifted = (angle + Math.PI / 2.0 + Math.PI / n) % (Math.PI * 2.0);
                newHover = (int) (shifted / (Math.PI * 2.0) * n) % n;
            }
        }
        hoveredSlice = newHover;

        if (hoveredSlice != lastHoveredSlice) {
            if (hoveredSlice != -1) {
                float pitch = hoveredSlice == -2 ? 1.32F : (1.10F + (hoveredSlice % 12) * 0.035F);
                playClick(pitch);
            }
            lastHoveredSlice = hoveredSlice;
        }

        for (int i = 0; i < Math.min(n, sliceHoverAnim.length); i++) {
            float target = (i == hoveredSlice) ? 1.0F : 0.0F;
            sliceHoverAnim[i] = Mth.lerp(smooth, sliceHoverAnim[i], target);
        }
        centerHoverAnim = Mth.lerp(smooth, centerHoverAnim, hoveredSlice == -2 ? 1.0F : 0.0F);

        GuiRenderState guiState = ((GuiGraphicsExtractorAccessor) g).voxelshift$getGuiRenderState();
        Matrix3x2f pose = new Matrix3x2f(g.pose());

        submitArc(guiState, pose, cx, cy, outerR, outerR + 2.0F, 0.0, Math.PI * 2.0, 64, 0x7732E0C4, 0x1132E0C4);

        if (n > 0) {
            double step = (Math.PI * 2.0) / n;
            double gap = n > 1 ? (dense ? 0.012 : 0.015) : 0.0;
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < n; i++) {
                    boolean isPopped = sliceHoverAnim[i] > 0.05F;
                    if ((pass == 0 && isPopped) || (pass == 1 && !isPopped)) continue;

                    Slice s = pageSlices.get(i);
                    float p = sliceHoverAnim[i];
                    double centerAng = -Math.PI / 2.0 + i * step;
                    double a0 = centerAng - step * 0.5 + gap * 0.5;
                    double a1 = centerAng + step * 0.5 - gap * 0.5;
                    int segs = Math.max(8, 72 / n);

                    float scx = cx + (float) Math.cos(centerAng) * (p * 5.0F);
                    float scy = cy + (float) Math.sin(centerAng) * (p * 5.0F);
                    float rIn = innerR + 1.0F;
                    float rOut = outerR + p * 8.0F;

                    int accentRgb = switch (s.kind) {
                        case BLOCK -> 0x3BF5CA;
                        case MOB -> 0xC88BFF;
                        case PACK -> 0xFFD04A;
                        case PLAYER -> 0x38BDF8;
                        case PRESET -> 0x52FF9A;
                    };

                    if (p > 0.02F) {
                        int haloInner = (((int) (0x90 * p)) << 24) | accentRgb;
                        submitArc(guiState, pose, scx, scy, rOut - 1.0F, rOut + 7.0F * p, a0 - 0.01, a1 + 0.01, segs, haloInner, accentRgb);
                    }

                    int baseInner = switch (s.kind) {
                        case BLOCK -> lerpArgb(0xB409111C, 0xE614665F, p);
                        case MOB -> lerpArgb(0xB409111C, 0xE63D2278, p);
                        case PACK -> lerpArgb(0xB409111C, 0xE66B4C12, p);
                        case PLAYER -> lerpArgb(0xB409111C, 0xE6144C73, p);
                        case PRESET -> lerpArgb(0xB4091916, 0xE6167346, p);
                    };
                    int baseOuter = switch (s.kind) {
                        case BLOCK -> lerpArgb(0xC2132033, 0xF224A396, p);
                        case MOB -> lerpArgb(0xC2132033, 0xF26A3DC7, p);
                        case PACK -> lerpArgb(0xC2132033, 0xF2C28B1E, p);
                        case PLAYER -> lerpArgb(0xC2132033, 0xF2288AD1, p);
                        case PRESET -> lerpArgb(0xC2122B24, 0xF228C478, p);
                    };
                    submitArc(guiState, pose, scx, scy, rIn, rOut, a0, a1, segs, baseInner, baseOuter);

                    int rimCol = lerpArgb(0x99264B63, 0xFF000000 | accentRgb, 0.35F + 0.65F * p);
                    float rimThick = 2.0F + p * 2.2F;
                    submitArc(guiState, pose, scx, scy, rOut - rimThick, rOut, a0, a1, segs, rimCol, rimCol);

                    if (p > 0.08F) {
                        int innerGlow = (((int) (0xAA * p)) << 24) | 0xFFFFFF;
                        submitArc(guiState, pose, scx, scy, rIn, rIn + 1.8F, a0, a1, segs, innerGlow, innerGlow);
                    }
                }
            }
        }

        float hubR = innerR + centerHoverAnim * 3.0F;
        if (centerHoverAnim > 0.02F) {
            int hubHalo = (((int) (0x80 * centerHoverAnim)) << 24) | 0x3BF5CA;
            submitArc(guiState, pose, cx, cy, hubR - 1.0F, hubR + 5.5F * centerHoverAnim, 0.0, Math.PI * 2.0, 48, hubHalo, 0x003BF5CA);
        }
        submitArc(guiState, pose, cx, cy, 0.0F, hubR, 0.0, Math.PI * 2.0, 48,
                lerpArgb(0xCC0D1522, 0xEC1B736A, centerHoverAnim),
                lerpArgb(0xD4121D2E, 0xEC14544D, centerHoverAnim));
        submitArc(guiState, pose, cx, cy, hubR - 2.0F, hubR + 0.5F, 0.0, Math.PI * 2.0, 48,
                lerpArgb(0xCC335775, 0xFF52FFDA, centerHoverAnim),
                lerpArgb(0xCC335775, 0xFF52FFDA, centerHoverAnim));

        String title;
        if (hoveredSlice >= 0 && hoveredSlice < n) {
            Slice hs = pageSlices.get(hoveredSlice);
            boolean unlocked = isSliceUnlocked(hs);
            String tag = switch (hs.kind) {
                case BLOCK -> " §7(Block)";
                case MOB -> " §d(Mob)";
                case PACK -> " §6(Pack)";
                case PLAYER -> " §b(Player)";
                case PRESET -> " §a★(" + (hs.preset != null ? hs.preset.describeSummary() : "Combo") + ")";
            };
            title = unlocked ? ("§b✦ §f" + hs.label + tag) : ("§c🔒 §7" + hs.label + " §e(Kill to unlock)");
        } else if (hoveredSlice == -2) {
            title = "§a✦ Human §7(R:Swarm)";
        } else if (isRandomMixMode) {
            title = "§b§lVOXELSHIFT §eRandom Mix";
        } else if (totalPages > 1) {
            title = "§b§lVOXELSHIFT §7Wheel §b" + (currentPage + 1) + "/" + totalPages;
        } else {
            title = "§b§lVOXELSHIFT §7Quick Wheel";
        }
        int titleW = this.font.width(title);
        g.fill(cx - titleW / 2 - 5, titleY - 2, cx + titleW / 2 + 5, titleY + 10, 0xBB080D16);
        g.centeredText(this.font, title, cx, titleY, 0xFFFFFFFF);

        g.centeredText(this.font, hoveredSlice == -2 ? "§b§lHuman" : "§fHuman", cx, cy - 8, 0xFFFFFFFF);
        g.centeredText(this.font, "§7R:Swarm", cx, cy + 2, 0xFFB8C8D8);

        if (n > 0) {
            double step = (Math.PI * 2.0) / n;
            float baseMidR = (innerR + outerR) * (dense ? 0.56F : 0.55F);
            int chordPx = Math.max(24, (int) (baseMidR * 2.0 * Math.sin(Math.PI / Math.max(3, n)) * 0.84));
            for (int i = 0; i < n; i++) {
                Slice s = pageSlices.get(i);
                float p = sliceHoverAnim[i];
                double theta = -Math.PI / 2.0 + i * step;
                float midR = baseMidR + p * 7.5F;
                int ix = cx + (int) Math.round(Math.cos(theta) * midR);
                int iy = cy + (int) Math.round(Math.sin(theta) * midR);

                boolean unlocked = isSliceUnlocked(s);
                g.fakeItem(s.icon, ix - 8, iy - (dense ? 8 : 11));
                if (!unlocked) {
                    g.centeredText(this.font, "§c🔒", ix + 6, iy - (dense ? 10 : 13), 0xFFFFD04A);
                }
                if (!dense || p > 0.25F) {
                    String shortName = s.label;
                    if (this.font.width(shortName) > chordPx) {
                        shortName = this.font.plainSubstrByWidth(shortName, Math.max(12, chordPx - 6)) + "..";
                    }
                    String col = !unlocked ? "§8" : (p > 0.35F ? "§f§l" : "§7");
                    g.centeredText(this.font, col + shortName, ix, iy + (dense ? 7 : 6), 0xFFFFFFFF);
                }
            }
        }

        for (PillRect pill : bottomPills) {
            boolean hov = pill.id() == hoveredPillId;
            int bg = pill.active() ? 0xE6155E58 : (hov ? 0xE6223C54 : 0xCC0A111C);
            int border = pill.active() ? 0xFF3BF5CA : (hov ? 0xFF66C2FF : 0xAA29425C);
            g.fill(pill.x(), pill.y(), pill.x() + pill.w(), pill.y() + pill.h(), bg);
            g.outline(pill.x(), pill.y(), pill.w(), pill.h(), border);
            g.centeredText(this.font, pill.label(), pill.x() + pill.w() / 2, pill.y() + 3, 0xFFFFFFFF);
        }

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private static int lerpArgb(int c0, int c1, float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        int a = (int) Mth.lerp(t, (c0 >>> 24) & 0xFF, (c1 >>> 24) & 0xFF);
        int r = (int) Mth.lerp(t, (c0 >>> 16) & 0xFF, (c1 >>> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (c0 >>> 8) & 0xFF, (c1 >>> 8) & 0xFF);
        int b = (int) Mth.lerp(t, c0 & 0xFF, c1 & 0xFF);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static void submitArc(
            GuiRenderState guiState,
            Matrix3x2f pose,
            float cx, float cy,
            float rIn, float rOut,
            double a0, double a1,
            int segments,
            int innerColor, int outerColor
    ) {
        int minX = (int) Math.floor(cx - rOut - 2);
        int minY = (int) Math.floor(cy - rOut - 2);
        int size = (int) Math.ceil(rOut * 2 + 4);
        ScreenRectangle bounds = new ScreenRectangle(minX, minY, size, size);
        guiState.addGuiElement(new RadialArcElement(
                RenderPipelines.GUI, TextureSetup.noTexture(), pose,
                cx, cy, rIn, rOut, a0, a1, segments, innerColor, outerColor, bounds
        ));
    }

    private record RadialArcElement(
            RenderPipeline pipeline,
            TextureSetup textureSetup,
            Matrix3x2fc pose,
            float cx, float cy,
            float rIn, float rOut,
            double a0, double a1,
            int segments,
            int innerColor, int outerColor,
            ScreenRectangle bounds
    ) implements GuiElementRenderState {

        @Override
        public void buildVertices(VertexConsumer vc) {
            double da = (a1 - a0) / Math.max(1, segments);
            for (int i = 0; i < segments; i++) {
                double t0 = a0 + i * da;
                double t1 = t0 + da;
                float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0);
                float c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);

                float ix0 = cx + c0 * rIn, iy0 = cy + s0 * rIn;
                float ox0 = cx + c0 * rOut, oy0 = cy + s0 * rOut;
                float ox1 = cx + c1 * rOut, oy1 = cy + s1 * rOut;
                float ix1 = cx + c1 * rIn, iy1 = cy + s1 * rIn;

                vc.addVertexWith2DPose(pose, ix0, iy0).setColor(innerColor);
                vc.addVertexWith2DPose(pose, ix1, iy1).setColor(innerColor);
                vc.addVertexWith2DPose(pose, ox1, oy1).setColor(outerColor);
                vc.addVertexWith2DPose(pose, ox0, oy0).setColor(outerColor);
            }
        }

        @Override
        public ScreenRectangle scissorArea() {
            return null;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {

        for (PillRect pill : bottomPills) {
            if (pill.contains(event.x(), event.y())) {
                if (pill.id() == -100) {
                    reloadAllEntries(true);
                    playClick(1.40F);
                } else if (pill.id() == -200) {
                    toggleSplitDensity();
                } else if (pill.id() >= 0) {
                    setPage(pill.id());
                }
                return true;
            }
        }

        Minecraft mc = Minecraft.getInstance();
        float yaw = mc.player != null ? mc.player.getYRot() : 0.0F;

        if (hoveredSlice == -2) {
            if (event.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.SET_SWARM));
            } else {
                ClientMorphBridge.sendAction(MorphActionPayload.simple(MorphActionPayload.Action.UNMORPH));
            }
            onClose();
            return true;
        }
        if (hoveredSlice >= 0 && hoveredSlice < pageSlices.size()) {
            Slice s = pageSlices.get(hoveredSlice);
            if (!isSliceUnlocked(s)) {
                playClick(0.65F);
                if (mc != null && mc.player != null) {
                    mc.player.sendOverlayMessage(Component.translatable("voxelshift.msg.mob_locked", Component.literal(s.label)));
                }
                return true;
            }
            VoxelShiftConfig.get().pushRecent(s.key);
            switch (s.kind) {
                case BLOCK -> ClientMorphBridge.sendAction(MorphActionPayload.morphBlock(s.block.defaultBlockState(), yaw));
                case MOB -> ClientMorphBridge.sendAction(MorphActionPayload.morphMob(BuiltInRegistries.ENTITY_TYPE.getKey(s.mob)));
                case PACK -> ClientMorphBridge.sendAction(MorphActionPayload.morphPack(s.packId));
                case PLAYER -> ClientMorphBridge.sendAction(MorphActionPayload.morphPlayer(s.packId));
                case PRESET -> ClientMorphBridge.applyPresetClient(s.preset);
            }
            onClose();
            return true;
        }
        onClose();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (vertical != 0) {
            if (isRandomMixMode) {
                reloadAllEntries(true);
                playClick(1.38F);
            } else if (totalPages > 1) {
                setPage(currentPage + (vertical > 0 ? -1 : 1));
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_COMMA) {
            onClose();
            return true;
        }

        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) {
            int idx = key - GLFW.GLFW_KEY_1;
            if (!isRandomMixMode && idx < totalPages) {
                setPage(idx);
                return true;
            }
        }
        if (key == GLFW.GLFW_KEY_LEFT) {
            setPage(currentPage - 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT) {
            setPage(currentPage + 1);
            return true;
        }
        syncMovementKeys();
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        syncMovementKeys();
        return super.keyReleased(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
