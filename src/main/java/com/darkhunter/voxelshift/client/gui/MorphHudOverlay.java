package com.darkhunter.voxelshift.client.gui;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.client.network.ClientMorphBridge;
import com.darkhunter.voxelshift.client.vision.CreatureVisionManager;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.LivingBlockEngine;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MorphChaosManager;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphEchoManager;
import com.darkhunter.voxelshift.morph.MorphEmote;
import com.darkhunter.voxelshift.morph.MorphHabitatEngine;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.morph.MorphMasteryManager;
import com.darkhunter.voxelshift.morph.MorphMode;
import com.darkhunter.voxelshift.morph.MorphOverdriveManager;
import com.darkhunter.voxelshift.morph.MorphPackRegistry;
import com.darkhunter.voxelshift.morph.MorphTrialManager;
import com.darkhunter.voxelshift.morph.PossessionManager;
import com.darkhunter.voxelshift.morph.PropHuntManager;
import com.darkhunter.voxelshift.morph.SwarmForm;
import com.darkhunter.voxelshift.morph.UniversalMountManager;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType;

import java.util.Locale;

public final class MorphHudOverlay {

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (!VoxelShiftConfig.get().showMorphHud) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        MorphData data = MorphManager.getClient(mc.player.getUUID());
        Font font = mc.font;
        boolean hasGlobalBanner = PropHuntManager.isRunning()
                || MorphTrialManager.isTrialActive(mc.player.getUUID())
                || MorphEchoManager.isRecording(mc.player.getUUID())
                || MorphEchoManager.isPlaying(mc.player.getUUID())
                || mc.player.isPassenger();
        if (data.isDefaultHuman() && !hasGlobalBanner) return;

        if (!data.isDefaultHuman()) {
        boolean local = ClientMorphBridge.isLocalMode();
        String localBadge = local ? " §3[LOCAL]" : "";
        String scaleBadge = data.hasCustomScale()
                ? (" §b" + MorphData.formatScale(data.morphScale()) + "x")
                : "";

        int masteryLvl = MorphMasteryManager.getLevel(data);
        String masteryBadge = masteryLvl >= 2 ? (" §6★" + masteryLvl) : "";
        boolean chaosOn = MorphChaosManager.isChaosActive(mc.player.getUUID());
        String chaosTag = chaosOn ? (" §d⚡" + MorphChaosManager.getRemainingSeconds(mc.player.getUUID()) + "s") : "";

        graphics.pose().pushPose();
        graphics.pose().scale(0.66F, 0.66F, 1.0F);

        int x = 7;
        int y = 7;
        int w = 164;

        if (data.isPlayerDisguise() && !data.hasPossessedHost()) {
            int h = 16;
            drawCard(graphics, x, y, w, h, 0xFF38BDF8);
            graphics.drawString(font, "§b👤 §f" + trim(font, data.playerName(), w - 54) + scaleBadge + chaosTag + localBadge, x + 5, y + 4, 0xFFFFFFFF);
        } else if (data.isHuman()) {
            int h = 16;
            drawCard(graphics, x, y, w, h, 0xFF33F2C4);
            graphics.drawString(font, "§a✦ Human" + scaleBadge + chaosTag + localBadge, x + 5, y + 4, 0xFFFFFFFF);
        } else if (data.isBlock() && !data.hasPossessedHost()) {
            String blockName = data.blockState().getBlock().getName().getString();
            LivingBlockEngine.BlockSkillInfo bSkill = LivingBlockEngine.describeSkill(data.blockState());
            int h = 30;
            drawCard(graphics, x, y, w, h, data.gridSnapped() ? 0xFF33F2C4 : 0xFF4AA8FF);
            String lockTag = data.gridSnapped() ? " §a🔒" : (data.rotationLocked() ? " §e🔒" : "");
            graphics.drawString(font, "§b■ §f" + trim(font, blockName, w - 64) + lockTag + masteryBadge + scaleBadge + localBadge, x + 5, y + 4, 0xFFFFFFFF);
            drawSkillBar(graphics, font, x + 5, y + 15, w - 10,
                    "Z", bSkill.name(), data.primaryCooldownTicks(), bSkill.cooldownTicks(), 0xFF33F2C4);
        } else if (data.hasGameplayMob()) {
            boolean possessed = data.hasPossessedHost();
            EntityType<?> type = data.resolveGameplayEntityType();
            MobProfile profile = MobProfileRegistry.get(type, mc.level);
            MorphPackRegistry.MorphPack pack = possessed ? null : data.resolvePack();
            ChimeraSpec ch = possessed ? null : data.resolveChimera();
            String mobName;
            if (possessed) {
                String hostNm = type != null ? type.getDescription().getString() : "Creature";
                String visNm = data.isBlock() ? data.blockState().getBlock().getName().getString()
                        : (data.isPlayerDisguise() ? data.playerName()
                        : (data.isChimera() && data.resolveChimera() != null ? data.resolveChimera().name()
                        : (data.resolveEntityType() != null ? data.resolveEntityType().getDescription().getString() : "")));
                mobName = (!visNm.isEmpty() && !visNm.equals(hostNm)) ? (hostNm + " §7(" + visNm + ")") : hostNm;
            } else {
                mobName = ch != null ? ("⚗ " + ch.name())
                        : (pack != null ? ("⚔ " + pack.displayName()) : (type != null ? type.getDescription().getString() : "Creature"));
            }
            int curHp = (int) Math.ceil(mc.player.getHealth());
            int maxHp = (int) Math.round(mc.player.getMaxHealth());

            String primaryName;
            int primaryMaxCd;
            String secondaryName;
            int secondaryMaxCd;
            if (ch != null) {
                EntityType<?> zt = ch.resolvePrimarySkill();
                EntityType<?> xt = ch.resolveSecondarySkill();
                MobProfile zp = zt != null ? MobProfileRegistry.get(zt, mc.level) : profile;
                MobProfile xp = xt != null ? MobProfileRegistry.get(xt, mc.level) : profile;
                primaryName = zp.primarySkillName;
                primaryMaxCd = zp.primaryCooldownTicks;
                boolean xUsesPrimary = ch.hasCustomSecondary() || xp.secondarySkillName.isEmpty();
                secondaryName = xUsesPrimary ? xp.primarySkillName : xp.secondarySkillName;
                secondaryMaxCd = xUsesPrimary ? xp.primaryCooldownTicks : xp.secondaryCooldownTicks;
            } else {
                primaryName = pack != null ? pack.primarySkillName() : profile.primarySkillName;
                primaryMaxCd = pack != null ? pack.primaryCooldownTicks() : profile.primaryCooldownTicks;
                secondaryName = pack != null ? pack.secondarySkillName() : profile.secondarySkillName;
                secondaryMaxCd = pack != null ? pack.secondaryCooldownTicks() : profile.secondaryCooldownTicks;
            }
            boolean hasSec = !secondaryName.isEmpty();
            boolean chargeable = MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.CHARGED_WEAPON_SKILL);
            int h = hasSec ? 44 : 30;

            drawCard(graphics, x, y, w, h, ch != null ? 0xFFFF66E6 : (pack != null ? 0xFFFFC847 : 0xFF9B6BFF));
            String extraState = "";
            if (PossessionManager.isPossessing(mc.player.getUUID())) extraState = " §d[👁]";
            else if (data.isSilverfishBurrowed()) extraState = " §a[STONE]";
            else if (type == EntityType.PUFFERFISH) extraState = " §e[P" + Math.floorMod(data.variantIndex(), 3) + "]";
            else if (data.activeEmote() != MorphEmote.NONE) extraState = " §d[" + data.activeEmote().key + "]";
            CreatureVisionManager.VisionKind visKind = CreatureVisionManager.resolveVision(data);
            if (VoxelShiftConfig.get().enableCreatureVision && visKind != CreatureVisionManager.VisionKind.NONE) {
                extraState += " §b◉";
            }
            MorphHabitatEngine.Habitat hab = MorphHabitatEngine.getActiveHabitat(mc.player.getUUID());
            String habTag = hab != MorphHabitatEngine.Habitat.NONE ? (" " + hab.icon) : "";
            String hpTag = local ? localBadge : (curHp < maxHp ? (" §e" + curHp + "/" + maxHp) : (" §c♥" + maxHp));
            graphics.drawString(font, (ch != null ? "§d" : (pack != null ? "§6" : "§d✦ §f")) + trim(font, mobName, w - 82) + masteryBadge + scaleBadge + habTag + extraState + chaosTag + hpTag, x + 5, y + 4, 0xFFFFFFFF);

            drawSkillBar(graphics, font, x + 5, y + 15, w - 10,
                    chargeable ? "Hold Z" : "Z", primaryName, data.primaryCooldownTicks(), primaryMaxCd, 0xFF2FE6A6);

            if (hasSec) {
                drawSkillBar(graphics, font, x + 5, y + 29, w - 10,
                        "X", secondaryName, data.secondaryCooldownTicks(), secondaryMaxCd, 0xFF4CA8FF);
            }
        } else {
            boolean isSwarm = data.mode() == MorphMode.SWARM;
            int h = isSwarm ? 30 : 16;
            drawCard(graphics, x, y, w, h, isSwarm ? 0xFF22F3FF : 0xFFF5A623);
            if (isSwarm) {
                SwarmForm sf = SwarmForm.fromMorphData(data);
                String modePill = data.specialToggle() ? " §6M" : " §aA";
                String label = "§b" + sf.icon + " §f" + sf.displayName + modePill + scaleBadge + localBadge;
                graphics.drawString(font, trim(font, label, w - 8), x + 5, y + 4, 0xFFFFFFFF);
                drawSkillBar(graphics, font, x + 5, y + 15, w - 10,
                        "X", "Particle Beam", data.secondaryCooldownTicks(), 40, 0xFF22F3FF);
            } else {
                String label = "§6■ Voxel Cube" + scaleBadge + localBadge;
                graphics.drawString(font, trim(font, label, w - 8), x + 5, y + 4, 0xFFFFFFFF);
            }
        }

        graphics.pose().popPose();
        }

        int topBannerY = 6;
        if (PropHuntManager.isRunning()) {
            String ph = PropHuntManager.getHudSummary();
            if (!ph.isEmpty()) {
                int sw = graphics.guiWidth();
                int pw = font.width(ph) + 14;
                graphics.fill((sw - pw) / 2, topBannerY, (sw + pw) / 2, topBannerY + 13, 0xCC0C121D);
                graphics.renderOutline((sw - pw) / 2, topBannerY, pw, 13, 0xFF33F2C4);
                graphics.drawCenteredString(font, ph, sw / 2, topBannerY + 3, 0xFFFFFFFF);
                topBannerY += 16;
            }
        }
        if (MorphTrialManager.isTrialActive(mc.player.getUUID())) {
            String tr = MorphTrialManager.getHudSummary(mc.player.getUUID());
            if (!tr.isEmpty()) {
                int sw = graphics.guiWidth();
                int tw = Math.min(sw - 20, font.width(tr) + 14);
                graphics.fill((sw - tw) / 2, topBannerY, (sw + tw) / 2, topBannerY + 13, 0xCC181209);
                graphics.renderOutline((sw - tw) / 2, topBannerY, tw, 13, 0xFFFFC847);
                graphics.drawCenteredString(font, trim(font, tr, tw - 8), sw / 2, topBannerY + 3, 0xFFFFFFFF);
                topBannerY += 16;
            }
        }
        if (MorphEchoManager.isRecording(mc.player.getUUID()) || MorphEchoManager.isPlaying(mc.player.getUUID())) {
            boolean rec = MorphEchoManager.isRecording(mc.player.getUUID());
            String ec = rec
                    ? ("§c● REC ECHO §f" + MorphEchoManager.getRecordingRemainingSeconds(mc.player.getUUID()) + "s")
                    : "§d▶ MORPH ECHO";
            int sw = graphics.guiWidth();
            int ew = font.width(ec) + 14;
            EssentialUiTheme.drawBeveledRect(graphics, (sw - ew) / 2, topBannerY, ew, 13, 0xE6161C27, rec ? EssentialUiTheme.ACCENT_ROSE : EssentialUiTheme.ACCENT_PURPLE);
            graphics.drawCenteredString(font, ec, sw / 2, topBannerY + 3, 0xFFFFFFFF);
            topBannerY += 16;
        }
        if (mc.player.isPassenger() && mc.player.getVehicle() != null
                && UniversalMountManager.isAuthorizedMount(mc.player.getUUID(), mc.player.getVehicle().getUUID())) {
            Entity veh = mc.player.getVehicle();
            boolean isPlayerVeh = veh instanceof net.minecraft.world.entity.player.Player;
            String rm = isPlayerVeh
                    ? ("§b🐴 " + veh.getName().getString())
                    : ("§a🐴 " + veh.getName().getString());
            int sw = graphics.guiWidth();
            int rw = font.width(rm) + 14;
            EssentialUiTheme.drawBeveledRect(graphics, (sw - rw) / 2, topBannerY, rw, 13, 0xE611151D, isPlayerVeh ? EssentialUiTheme.ACCENT_COBALT : EssentialUiTheme.ACCENT_MINT);
            graphics.drawCenteredString(font, rm, sw / 2, topBannerY + 3, 0xFFFFFFFF);
        }

        boolean odActive = MorphOverdriveManager.isOverdriveActive(mc.player.getUUID());
        int odCharge = MorphOverdriveManager.getCharge(mc.player.getUUID());
        if (odActive || odCharge >= 20) {
            String odText = odActive
                    ? ("§6§l⚡ OVERDRIVE: §e" + MorphOverdriveManager.getActiveSeconds(mc.player.getUUID()) + "s")
                    : (odCharge >= 100
                    ? "§6§l⚡ OVERDRIVE READY"
                    : ("§e⚡ Overdrive: §f" + odCharge + "%"));
            int sw = graphics.guiWidth();
            int sh = graphics.guiHeight();
            int ow = font.width(odText) + 12;
            int oy = data.isCarryingEntity() ? (sh - 72) : (sh - 56);
            graphics.fill((sw - ow) / 2, oy, (sw + ow) / 2, oy + 12, 0xCC161024);
            graphics.renderOutline((sw - ow) / 2, oy, ow, 12, odActive || odCharge >= 100 ? 0xFFFFD04A : 0xFF9B6BFF);
            graphics.drawCenteredString(font, odText, sw / 2, oy + 2, 0xFFFFFFFF);
        }

        if (data.isCarryingEntity() && mc.level != null) {
            Entity carried = mc.level.getEntity(data.carriedEntityId());
            String cname = carried != null ? carried.getName().getString() : "Entity";
            String msg = "§e✋ " + cname;
            int sw = graphics.guiWidth();
            int sh = graphics.guiHeight();
            int mw = font.width(msg) + 12;
            graphics.fill((sw - mw) / 2, sh - 56, (sw + mw) / 2, sh - 44, 0xCC121824);
            graphics.renderOutline((sw - mw) / 2, sh - 56, mw, 12, 0xFFFFD04A);
            graphics.drawCenteredString(font, msg, sw / 2, sh - 54, 0xFFFFFFFF);
        }

        if (VoxelShiftClient.isChargingSkill()) {
            float prog = VoxelShiftClient.getChargeProgress();
            int sw = graphics.guiWidth();
            int sh = graphics.guiHeight();
            int barW = 74;
            int barH = 6;
            int bx = (sw - barW) / 2;
            int by = sh / 2 + 16;
            boolean maxPower = prog >= 0.90F;
            int fillCol = maxPower ? 0xFFFFD84D : 0xFF33F2C4;

            graphics.fill(bx - 1, by - 1, bx + barW + 1, by + barH + 1, 0xCC090F18);
            graphics.fill(bx, by, bx + (int) (barW * prog), by + barH, fillCol);
            graphics.renderOutline(bx - 1, by - 1, barW + 2, barH + 2, maxPower ? 0xFFFFE57F : 0xFF28D7B8);
            String pct = maxPower ? "§6§l⚡ MAX" : ("§b⚡ " + Math.round(prog * 100) + "%");
            graphics.drawCenteredString(font, pct, sw / 2, by + 9, 0xFFFFFFFF);
        }
    }

    private static void drawCard(GuiGraphics g, int x, int y, int w, int h, int accentColor) {
        EssentialUiTheme.drawBeveledRect(g, x, y, w, h, EssentialUiTheme.SURFACE_WINDOW, EssentialUiTheme.BORDER_SUBTLE);
        g.fill(x + 1, y + 2, x + 3, y + h - 2, accentColor);
        g.fill(x + 2, y + 1, x + w - 2, y + 2, EssentialUiTheme.TOP_SHEEN);
    }

    private static void drawSkillBar(
            GuiGraphics g, Font font,
            int x, int y, int w,
            String keyLabel, String skillName,
            int cdTicks, int maxCdTicks, int readyColor
    ) {
        g.fill(x, y, x + w, y + 12, 0xAA141D2B);
        if (cdTicks <= 0) {
            g.fill(x, y + 10, x + w, y + 12, readyColor);
            g.drawString(font, "§e[" + keyLabel + "] §f" + trim(font, skillName, w - 34), x + 3, y + 1, 0xFFFFFFFF);
        } else {
            float frac = 1.0F - Math.min(1.0F, (float) cdTicks / Math.max(1, maxCdTicks));
            int fillW = (int) (w * frac);
            g.fill(x, y + 10, x + fillW, y + 12, 0xFFFFB020);
            String cdText = String.format(Locale.US, "%.1fs", cdTicks / 20.0F);
            g.drawString(font, "§7[" + keyLabel + "] " + trim(font, skillName, w - 52), x + 3, y + 1, 0xFFAAAAAA);
            g.drawString(font, "§c" + cdText, x + w - font.width(cdText) - 3, y + 1, 0xFFFFFFFF);
        }
    }

    private static String trim(Font font, String text, int maxW) {
        if (maxW <= 8) return "";
        if (font.width(text) <= maxW) return text;
        String s = text;
        while (s.length() > 1 && font.width(s + "..") > maxW) {
            s = s.substring(0, s.length() - 1);
        }
        return s + "..";
    }
}
