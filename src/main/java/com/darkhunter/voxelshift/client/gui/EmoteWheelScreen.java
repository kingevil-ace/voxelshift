package com.darkhunter.voxelshift.client.gui;

import com.darkhunter.voxelshift.client.mixin.GuiGraphicsExtractorAccessor;
import com.darkhunter.voxelshift.client.mixin.KeyMappingAccessor;
import com.darkhunter.voxelshift.client.network.ClientMorphBridge;
import com.darkhunter.voxelshift.morph.MorphEmote;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.network.MorphActionPayload;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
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
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import com.mojang.blaze3d.platform.InputConstants;

public class EmoteWheelScreen extends Screen {
    private static final MorphEmote[] EMOTES = MorphEmote.wheelEmotes();
    private final float[] hoverAnim = new float[EMOTES.length];
    private float centerHoverAnim = 0.0F;
    private int hoveredSlice = -1;
    private int lastHoveredSlice = -1;
    private long lastFrameNanos = 0L;

    public EmoteWheelScreen() {
        super(Component.translatable("voxelshift.ui.emote_title"));
    }

    public int getEmoteCount() {
        return EMOTES.length;
    }

    private void syncMovementKeys() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null || mc.options == null) return;
        KeyMapping[] moveKeys = {
                mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight,
                mc.options.keyJump, mc.options.keyShift, mc.options.keySprint
        };
        for (KeyMapping km : moveKeys) {
            if (km == null) continue;
            InputConstants.Key k = ((KeyMappingAccessor) km).voxelshift$getKey();
            if (k != null && k.getType() == InputConstants.Type.KEYBOARD && k.getValue() != InputConstants.UNKNOWN.getValue()) {
                km.setDown(InputConstants.isKeyDown(k.getValue()));
            }
        }
    }

    private static void playClick(float pitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.52F));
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

        int n = EMOTES.length;
        int cx = this.width / 2;
        int cy = (this.height - 22) / 2;
        float outerR = Math.min(88.0F, Math.max(54.0F, (this.height - 90) * 0.45F));
        float innerR = Math.max(20.0F, outerR * 0.30F);

        double dx = mouseX - cx;
        double dy = mouseY - cy;
        double dist = Math.hypot(dx, dy);
        if (dist <= innerR + 2.0) {
            hoveredSlice = -2;
        } else if (dist <= outerR + 24.0) {
            double angle = Math.atan2(dy, dx);
            if (angle < 0) angle += Math.PI * 2.0;
            double shifted = (angle + Math.PI / 2.0 + Math.PI / n) % (Math.PI * 2.0);
            hoveredSlice = (int) (shifted / (Math.PI * 2.0) * n) % n;
        } else {
            hoveredSlice = -1;
        }

        if (hoveredSlice != lastHoveredSlice) {
            if (hoveredSlice != -1) {
                playClick(hoveredSlice == -2 ? 0.95F : (1.12F + hoveredSlice * 0.04F));
            }
            lastHoveredSlice = hoveredSlice;
        }

        for (int i = 0; i < n; i++) {
            hoverAnim[i] = Mth.lerp(smooth, hoverAnim[i], i == hoveredSlice ? 1.0F : 0.0F);
        }
        centerHoverAnim = Mth.lerp(smooth, centerHoverAnim, hoveredSlice == -2 ? 1.0F : 0.0F);

        Minecraft mc = Minecraft.getInstance();
        MorphEmote activeEmote = (mc != null && mc.player != null)
                ? MorphManager.getClient(mc.player.getUUID()).activeEmote()
                : MorphEmote.NONE;

        GuiRenderState guiState = ((GuiGraphicsExtractorAccessor) g).voxelshift$getGuiRenderState();
        Matrix3x2f pose = new Matrix3x2f(g.pose());

        submitArc(guiState, pose, cx, cy, outerR, outerR + 2.0F, 0.0, Math.PI * 2.0, 64, 0x88FF9CE6, 0x11FF9CE6);

        double step = (Math.PI * 2.0) / n;
        double gap = 0.016;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                boolean popped = hoverAnim[i] > 0.05F;
                if ((pass == 0 && popped) || (pass == 1 && !popped)) continue;

                MorphEmote em = EMOTES[i];
                float p = hoverAnim[i];
                boolean isCurrent = (activeEmote == em);
                double centerAng = -Math.PI / 2.0 + i * step;
                double a0 = centerAng - step * 0.5 + gap * 0.5;
                double a1 = centerAng + step * 0.5 - gap * 0.5;

                float scx = cx + (float) Math.cos(centerAng) * (p * 5.0F);
                float scy = cy + (float) Math.sin(centerAng) * (p * 5.0F);
                float rIn = innerR + 1.0F;
                float rOut = outerR + p * 8.0F;

                if (p > 0.02F) {
                    int halo = (((int) (0x90 * p)) << 24) | em.accentRgb;
                    submitArc(guiState, pose, scx, scy, rOut - 1.0F, rOut + 7.0F * p, a0 - 0.01, a1 + 0.01, 10, halo, em.accentRgb);
                }

                int fillIn = lerpArgb(isCurrent ? 0xCC1E3A36 : 0xB4101321, (0xE6 << 24) | dimRgb(em.accentRgb, 0.45F), p);
                int fillOut = lerpArgb(isCurrent ? 0xD62A5E56 : 0xC41A1E33, (0xF2 << 24) | dimRgb(em.accentRgb, 0.72F), p);
                submitArc(guiState, pose, scx, scy, rIn, rOut, a0, a1, 10, fillIn, fillOut);

                int rimCol = lerpArgb(isCurrent ? (0xFF000000 | em.accentRgb) : 0x99354566, 0xFF000000 | em.accentRgb, 0.35F + 0.65F * p);
                submitArc(guiState, pose, scx, scy, rOut - (2.0F + p * 2.0F), rOut, a0, a1, 10, rimCol, rimCol);
            }
        }

        float hubR = innerR + centerHoverAnim * 3.0F;
        submitArc(guiState, pose, cx, cy, 0.0F, hubR, 0.0, Math.PI * 2.0, 40,
                lerpArgb(0xCC141422, 0xEC662030, centerHoverAnim),
                lerpArgb(0xD41B1A2D, 0xEC8E2B40, centerHoverAnim));
        submitArc(guiState, pose, cx, cy, hubR - 2.0F, hubR + 0.5F, 0.0, Math.PI * 2.0, 40,
                lerpArgb(0xCC445577, 0xFFFF7A8A, centerHoverAnim),
                lerpArgb(0xCC445577, 0xFFFF7A8A, centerHoverAnim));

        String title;
        if (hoveredSlice >= 0 && hoveredSlice < n) {
            MorphEmote em = EMOTES[hoveredSlice];
            title = "§d✦ §f" + I18n.get("voxelshift.emote." + em.key);
        } else if (hoveredSlice == -2) {
            title = "§c■ " + I18n.get("voxelshift.ui.emote_stop_full");
        } else {
            title = I18n.get("voxelshift.ui.emote_header");
        }
        int tw = this.font.width(title);
        g.fill(cx - tw / 2 - 6, 10, cx + tw / 2 + 6, 22, 0xCC0A0E18);
        g.centeredText(this.font, title, cx, 12, 0xFFFFFFFF);

        String stopLbl = I18n.get("voxelshift.ui.emote_stop");
        g.centeredText(this.font, (hoveredSlice == -2 ? "§c§l" : "§7") + stopLbl, cx, cy - 4, 0xFFFFFFFF);

        float baseMidR = (innerR + outerR) * 0.55F;
        for (int i = 0; i < n; i++) {
            MorphEmote em = EMOTES[i];
            float p = hoverAnim[i];
            double theta = -Math.PI / 2.0 + i * step;
            float midR = baseMidR + p * 7.0F;
            int ix = cx + (int) Math.round(Math.cos(theta) * midR);
            int iy = cy + (int) Math.round(Math.sin(theta) * midR);

            g.fakeItem(new ItemStack(em.iconItem), ix - 8, iy - 11);
            String label = I18n.get("voxelshift.emote." + em.key);
            g.centeredText(this.font, (p > 0.35F ? "§f§l" : "§7") + label, ix, iy + 6, 0xFFFFFFFF);
        }

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private static int dimRgb(int rgb, float factor) {
        int r = (int) (((rgb >>> 16) & 0xFF) * factor);
        int g = (int) (((rgb >>> 8) & 0xFF) * factor);
        int b = (int) ((rgb & 0xFF) * factor);
        return (Mth.clamp(r, 0, 255) << 16) | (Mth.clamp(g, 0, 255) << 8) | Mth.clamp(b, 0, 255);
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
            GuiRenderState guiState, Matrix3x2f pose,
            float cx, float cy, float rIn, float rOut,
            double a0, double a1, int segments, int innerColor, int outerColor
    ) {
        int minX = (int) Math.floor(cx - rOut - 2);
        int minY = (int) Math.floor(cy - rOut - 2);
        int size = (int) Math.ceil(rOut * 2 + 4);
        guiState.addGuiElement(new EmoteArcElement(
                RenderPipelines.GUI, TextureSetup.noTexture(), pose,
                cx, cy, rIn, rOut, a0, a1, segments, innerColor, outerColor,
                new ScreenRectangle(minX, minY, size, size)
        ));
    }

    private record EmoteArcElement(
            RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2fc pose,
            float cx, float cy, float rIn, float rOut, double a0, double a1, int segments,
            int innerColor, int outerColor, ScreenRectangle bounds
    ) implements GuiElementRenderState {
        @Override
        public void buildVertices(VertexConsumer vc) {
            double da = (a1 - a0) / Math.max(1, segments);
            for (int i = 0; i < segments; i++) {
                double t0 = a0 + i * da;
                double t1 = t0 + da;
                float c0 = (float) Math.cos(t0), s0 = (float) Math.sin(t0);
                float c1 = (float) Math.cos(t1), s1 = (float) Math.sin(t1);
                vc.addVertexWith2DPose(pose, cx + c0 * rIn, cy + s0 * rIn).setColor(innerColor);
                vc.addVertexWith2DPose(pose, cx + c1 * rIn, cy + s1 * rIn).setColor(innerColor);
                vc.addVertexWith2DPose(pose, cx + c1 * rOut, cy + s1 * rOut).setColor(outerColor);
                vc.addVertexWith2DPose(pose, cx + c0 * rOut, cy + s0 * rOut).setColor(outerColor);
            }
        }

        @Override
        public ScreenRectangle scissorArea() {
            return null;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (hoveredSlice == -2) {
            ClientMorphBridge.sendAction(MorphActionPayload.triggerEmote(MorphEmote.NONE));
            onClose();
            return true;
        }
        if (hoveredSlice >= 0 && hoveredSlice < EMOTES.length) {
            ClientMorphBridge.sendAction(MorphActionPayload.triggerEmote(EMOTES[hoveredSlice]));
            onClose();
            return true;
        }
        onClose();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_SLASH) {
            onClose();
            return true;
        }
        if (key >= InputConstants.KEY_1 && key <= InputConstants.KEY_8) {
            ClientMorphBridge.sendAction(MorphActionPayload.triggerEmote(EMOTES[key - InputConstants.KEY_1]));
            onClose();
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
