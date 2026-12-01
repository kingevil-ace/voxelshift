package com.darkhunter.voxelshift.client.gui;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.client.network.ClientMorphBridge;
import com.darkhunter.voxelshift.client.vision.CreatureVisionManager;
import com.darkhunter.voxelshift.config.VoxelShiftConfig;
import com.darkhunter.voxelshift.morph.ChimeraSpec;
import com.darkhunter.voxelshift.morph.EntityTargetHelper;
import com.darkhunter.voxelshift.morph.LivingBlockEngine;
import com.darkhunter.voxelshift.morph.MobProfile;
import com.darkhunter.voxelshift.morph.MobProfileRegistry;
import com.darkhunter.voxelshift.morph.MorphChaosManager;
import com.darkhunter.voxelshift.morph.MorphData;
import com.darkhunter.voxelshift.morph.MorphEchoManager;
import com.darkhunter.voxelshift.morph.MorphEmote;
import com.darkhunter.voxelshift.morph.MorphHabitatEngine;
import com.darkhunter.voxelshift.morph.MorphInteractionManager;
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
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MorphHudOverlay {

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!VoxelShiftConfig.get().showMorphHud) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        MorphData data = MorphManager.getClient(mc.player.getUUID());
        Font font = mc.font;
        VoxelShiftConfig cfg = VoxelShiftConfig.get();
        boolean hasGlobalBanner = PropHuntManager.isRunning()
                || MorphTrialManager.isTrialActive(mc.player.getUUID())
                || MorphEchoManager.isRecording(mc.player.getUUID())
                || MorphEchoManager.isPlaying(mc.player.getUUID())
                || mc.player.isPassenger();
        boolean showKeyGuide = cfg.keyHintsMode > 0 && (mc.gui == null || mc.gui.screen() == null);
        if (data.isDefaultHuman() && !hasGlobalBanner && !showKeyGuide) return;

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

        graphics.pose().pushMatrix();
        graphics.pose().scale(0.72F, 0.72F);

        int x = 8;
        int y = 8;
        int w = 198;

        if (data.isPlayerDisguise() && !data.hasPossessedHost()) {
            int h = 36;
            drawCard(graphics, x, y, w, h, 0xFF38BDF8);
            graphics.text(font, "§b👤 §f" + trim(font, data.playerName(), w - 58) + scaleBadge + chaosTag + localBadge, x + 5, y + 4, 0xFFFFFFFF);
            graphics.text(font, "§7Disguised Player Skin + Cape + Tag", x + 5, y + 14, 0xFFB8C8D8);
            graphics.text(font, trim(font, "§7[M]Catalog [Sh+.]Decoy [Sh+B]Human", w - 8), x + 5, y + 25, 0xFFB8C8D8);
        } else if (data.isHuman()) {

            int h = 26;
            drawCard(graphics, x, y, w, h, 0xFF33F2C4);
            graphics.text(font, "§a✦ Human Form" + scaleBadge + chaosTag + localBadge, x + 5, y + 4, 0xFFFFFFFF);
            graphics.text(font, "§7[M] Resize / Reset 1x  [R-Alt] HUD", x + 5, y + 15, 0xFFB8C8D8);
        } else if (data.isBlock() && !data.hasPossessedHost()) {
            String blockName = data.blockState().getBlock().getName().getString();
            LivingBlockEngine.BlockSkillInfo bSkill = LivingBlockEngine.describeSkill(data.blockState());
            int h = 52;
            drawCard(graphics, x, y, w, h, data.gridSnapped() ? 0xFF33F2C4 : 0xFF4AA8FF);
            graphics.text(font, "§b✦ §f" + trim(font, blockName, w - 66) + masteryBadge + scaleBadge + chaosTag + localBadge, x + 5, y + 4, 0xFFFFFFFF);
            drawSkillBar(graphics, font, x + 5, y + 15, w - 10,
                    "Z", bSkill.name(), data.primaryCooldownTicks(), bSkill.cooldownTicks(), 0xFF33F2C4);
            String lockText = data.gridSnapped()
                    ? ("§a🔒 Locked (" + Math.round(data.lockedYaw()) + "°) §7• Player-Dmg Only")
                    : (data.rotationLocked() ? ("§e🔓 1×1 Climb (" + Math.round(data.lockedYaw()) + "°)") : "§7🔓 1×1 • Wall-Climb • Safe");
            graphics.text(font, trim(font, lockText, w - 10), x + 5, y + 29, 0xFFFFFFFF);
            graphics.text(font, trim(font, "§7[V]Lock [C]90° [Sh+.]Decoy [Sh+B]Human", w - 8), x + 5, y + 40, 0xFFB8C8D8);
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
            boolean hasVar = pack == null && ch == null && profile.has(MobProfile.Trait.HAS_VARIANTS);
            boolean chargeable = MorphPackRegistry.hasEffectiveTrait(data, MobProfile.Trait.CHARGED_WEAPON_SKILL);
            int h = hasSec ? 55 : 41;

            drawCard(graphics, x, y, w, h, ch != null ? 0xFFFF66E6 : (pack != null ? 0xFFFFC847 : 0xFF9B6BFF));
            String extraState = "";
            if (PossessionManager.isPossessing(mc.player.getUUID())) extraState = " §d[👁]";
            else if (data.isSilverfishBurrowed()) extraState = " §a[IN STONE]";
            else if (type == EntityTypes.PUFFERFISH) extraState = " §e[Puff:" + Math.floorMod(data.variantIndex(), 3) + "]";
            else if (data.activeEmote() != MorphEmote.NONE) extraState = " §d[" + data.activeEmote().key + "]";
            MorphHabitatEngine.Habitat hab = MorphHabitatEngine.getActiveHabitat(mc.player.getUUID());
            String habTag = hab != MorphHabitatEngine.Habitat.NONE ? (" " + hab.icon) : "";
            String hpTag = local ? localBadge : (curHp < maxHp ? (" §e" + curHp + "/" + maxHp) : (" §c♥" + maxHp));
            graphics.text(font, (ch != null ? "§d" : (pack != null ? "§6" : "§d✦ §f")) + trim(font, mobName, w - 96) + masteryBadge + scaleBadge + habTag + extraState + chaosTag + hpTag, x + 5, y + 4, 0xFFFFFFFF);

            drawSkillBar(graphics, font, x + 5, y + 15, w - 10,
                    chargeable ? "Hold Z" : "Z", primaryName, data.primaryCooldownTicks(), primaryMaxCd, 0xFF2FE6A6);

            if (hasSec) {
                drawSkillBar(graphics, font, x + 5, y + 29, w - 10,
                        "X", secondaryName, data.secondaryCooldownTicks(), secondaryMaxCd, 0xFF4CA8FF);
            }
            int hintY = hasSec ? y + 44 : y + 30;
            CreatureVisionManager.VisionKind visKind = CreatureVisionManager.resolveVision(data);
            boolean visOn = VoxelShiftConfig.get().enableCreatureVision && visKind != CreatureVisionManager.VisionKind.NONE;
            String visTag = visOn ? "§b[B]Vis" : "§7[B]Vis";
            String rideCarry = (MorphInteractionManager.isRideableMorph(data) ? " §a🐎" : "")
                    + (MorphInteractionManager.canCarryEntities(data) ? " §e✋" : "");
            String hint = hasVar
                    ? (visTag + " §7[C]Var [/]Emote" + rideCarry)
                    : (visTag + " §7[/]Emote [Shift+B]Human" + rideCarry);
            graphics.text(font, trim(font, hint, w - 8), x + 5, hintY, 0xFFB8C8D8);
        } else {
            int h = 28;
            boolean isSwarm = data.mode() == MorphMode.SWARM;
            drawCard(graphics, x, y, w, h, isSwarm ? 0xFF33F2C4 : 0xFFF5A623);
            if (isSwarm) {
                SwarmForm sf = SwarmForm.fromMorphData(data);
                String modePill = data.specialToggle() ? " §6[Manual]" : " §a[Auto]";
                String label = "§e" + sf.icon + " §f" + sf.displayName + modePill + scaleBadge + localBadge;
                graphics.text(font, trim(font, label, w - 8), x + 5, y + 4, 0xFFFFFFFF);
                graphics.text(font, trim(font, "§7[X]Beam [C]Mode [Z]Cube [Sh+B]End", w - 8), x + 5, y + 16, 0xFFB8C8D8);
            } else {
                String label = "§6✦ Cube Form" + scaleBadge + localBadge;
                graphics.text(font, label, x + 5, y + 4, 0xFFFFFFFF);
                graphics.text(font, "§7[Z]Human [V]Lock [C]90° [M]Catalog", x + 5, y + 16, 0xFFB8C8D8);
            }
        }

        graphics.pose().popMatrix();
        }

        int topBannerY = 6;
        if (PropHuntManager.isRunning()) {
            String ph = PropHuntManager.getHudSummary();
            if (!ph.isEmpty()) {
                int sw = graphics.guiWidth();
                int pw = font.width(ph) + 14;
                graphics.fill((sw - pw) / 2, topBannerY, (sw + pw) / 2, topBannerY + 13, 0xCC0C121D);
                graphics.outline((sw - pw) / 2, topBannerY, pw, 13, 0xFF33F2C4);
                graphics.centeredText(font, ph, sw / 2, topBannerY + 3, 0xFFFFFFFF);
                topBannerY += 16;
            }
        }
        if (MorphTrialManager.isTrialActive(mc.player.getUUID())) {
            String tr = MorphTrialManager.getHudSummary(mc.player.getUUID());
            if (!tr.isEmpty()) {
                int sw = graphics.guiWidth();
                int tw = Math.min(sw - 20, font.width(tr) + 14);
                graphics.fill((sw - tw) / 2, topBannerY, (sw + tw) / 2, topBannerY + 13, 0xCC181209);
                graphics.outline((sw - tw) / 2, topBannerY, tw, 13, 0xFFFFC847);
                graphics.centeredText(font, trim(font, tr, tw - 8), sw / 2, topBannerY + 3, 0xFFFFFFFF);
                topBannerY += 16;
            }
        }
        if (MorphEchoManager.isRecording(mc.player.getUUID()) || MorphEchoManager.isPlaying(mc.player.getUUID())) {
            boolean rec = MorphEchoManager.isRecording(mc.player.getUUID());
            String ec = rec
                    ? ("§c● REC ECHO §f" + MorphEchoManager.getRecordingRemainingSeconds(mc.player.getUUID()) + "s §7([Shift+/] Replay)")
                    : "§d▶ MORPH ECHO REPLAYING";
            int sw = graphics.guiWidth();
            int ew = font.width(ec) + 14;
            EssentialUiTheme.drawBeveledRect(graphics, (sw - ew) / 2, topBannerY, ew, 13, 0xE6161C27, rec ? EssentialUiTheme.ACCENT_ROSE : EssentialUiTheme.ACCENT_PURPLE);
            graphics.centeredText(font, ec, sw / 2, topBannerY + 3, 0xFFFFFFFF);
            topBannerY += 16;
        }
        if (mc.player.isPassenger() && mc.player.getVehicle() != null
                && UniversalMountManager.isAuthorizedMount(mc.player.getUUID(), mc.player.getVehicle().getUUID())) {
            Entity veh = mc.player.getVehicle();
            boolean isPlayerVeh = veh instanceof net.minecraft.world.entity.player.Player;
            String rm = isPlayerVeh
                    ? ("§b🐴 Riding Player: §f" + veh.getName().getString() + " §7(Passenger only)")
                    : ("§a🐴 Steering: §f" + veh.getName().getString() + " §7(WASD + Space • No mob skills)");
            int sw = graphics.guiWidth();
            int rw = font.width(rm) + 14;
            EssentialUiTheme.drawBeveledRect(graphics, (sw - rw) / 2, topBannerY, rw, 13, 0xE611151D, isPlayerVeh ? EssentialUiTheme.ACCENT_COBALT : EssentialUiTheme.ACCENT_MINT);
            graphics.centeredText(font, rm, sw / 2, topBannerY + 3, 0xFFFFFFFF);
        }

        boolean odActive = MorphOverdriveManager.isOverdriveActive(mc.player.getUUID());
        int odCharge = MorphOverdriveManager.getCharge(mc.player.getUUID());
        if (odActive || odCharge >= 20) {
            String odText = odActive
                    ? ("§6§l⚡ OVERDRIVE: §e" + MorphOverdriveManager.getActiveSeconds(mc.player.getUUID()) + "s §7(-50% CD)")
                    : (odCharge >= 100
                    ? "§6§l⚡ OVERDRIVE READY §e[Shift+Z]"
                    : ("§e⚡ Overdrive: §f" + odCharge + "%"));
            int sw = graphics.guiWidth();
            int sh = graphics.guiHeight();
            int ow = font.width(odText) + 12;
            int oy = data.isCarryingEntity() ? (sh - 72) : (sh - 56);
            graphics.fill((sw - ow) / 2, oy, (sw + ow) / 2, oy + 12, 0xCC161024);
            graphics.outline((sw - ow) / 2, oy, ow, 12, odActive || odCharge >= 100 ? 0xFFFFD04A : 0xFF9B6BFF);
            graphics.centeredText(font, odText, sw / 2, oy + 2, 0xFFFFFFFF);
        }

        if (data.isCarryingEntity() && mc.level != null) {
            Entity carried = mc.level.getEntity(data.carriedEntityId());
            String cname = carried != null ? carried.getName().getString() : "Entity";
            String msg = "§e✋ Carrying: §f" + cname + " §7— [Click / Shift+X] Throw!";
            int sw = graphics.guiWidth();
            int sh = graphics.guiHeight();
            int mw = font.width(msg) + 12;
            graphics.fill((sw - mw) / 2, sh - 56, (sw + mw) / 2, sh - 44, 0xCC121824);
            graphics.outline((sw - mw) / 2, sh - 56, mw, 12, 0xFFFFD04A);
            graphics.centeredText(font, msg, sw / 2, sh - 54, 0xFFFFFFFF);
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
            graphics.outline(bx - 1, by - 1, barW + 2, barH + 2, maxPower ? 0xFFFFE57F : 0xFF28D7B8);
            String pct = maxPower ? "§6§l⚡ MAX POWER (90% Aim)" : ("§b⚡ Charging " + Math.round(prog * 100) + "%");
            graphics.centeredText(font, pct, sw / 2, by + 9, 0xFFFFFFFF);
        }

        if (showKeyGuide) {
            renderKeybindHelperHud(graphics, font, mc, data, cfg.keyHintsMode);
        }
    }

    private static void renderKeybindHelperHud(
            GuiGraphicsExtractor g, Font font, Minecraft mc, MorphData data, int mode
    ) {
        String kG = keyTag(VoxelShiftClient.keyToolWheel, "G");
        String kH = keyTag(VoxelShiftClient.keyQuickSwap, "H");
        String kJ = keyTag(VoxelShiftClient.keyQuickPossess, "J");
        String kK = keyTag(VoxelShiftClient.keyQuickRide, "K");
        String kL = keyTag(VoxelShiftClient.keyTransformMob, "L");
        String kU = keyTag(VoxelShiftClient.keyKeyGuide, "U");
        String kM = keyTag(VoxelShiftClient.keyOpenMenu, "M");
        String kN = keyTag(VoxelShiftClient.keyAbsorbTarget, "N");
        String kB = keyTag(VoxelShiftClient.keyQuickMorph, "B");
        String kZ = keyTag(VoxelShiftClient.keyPrimarySkill, "Z");
        String kX = keyTag(VoxelShiftClient.keySecondarySkill, "X");
        String kC = keyTag(VoxelShiftClient.keyRotateBlock, "C");
        String kV = keyTag(VoxelShiftClient.keyLockBlock, "V");
        String kComma = keyTag(VoxelShiftClient.keyRadialWheel, ",");
        String kPeriod = keyTag(VoxelShiftClient.keyTauntVoice, ".");
        String kSlash = keyTag(VoxelShiftClient.keyEmoteWheel, "/");
        String kHud = keyTag(VoxelShiftClient.keyToggleHud, "R-Alt");

        if (mode >= 2) {

            float scale = 0.60F;
            g.pose().pushMatrix();
            g.pose().scale(scale, scale);

            int vw = (int) (g.guiWidth() / scale);
            int w = 236;
            int x = vw - w - 8;
            int y = 8;

            List<String[]> rows = new ArrayList<>();
            rows.add(new String[]{"HDR", "§b▸ " + tr("voxelshift.keys.sec_tools", "MOB & BOSS TOOLS (AIM)")});
            rows.add(new String[]{kG, tr("voxelshift.keys.g", "Tool Wheel | Sh: Pick Disguise")});
            rows.add(new String[]{kH, tr("voxelshift.keys.h", "Shape Swap | Sh: Body+Pos")});
            rows.add(new String[]{kJ, tr("voxelshift.keys.j", "Possess/Out | Sh: Disguise Mob")});
            rows.add(new String[]{kK, tr("voxelshift.keys.k", "Ride Any | Sh: DNA Fuse")});
            rows.add(new String[]{kL, tr("voxelshift.keys.l", "Transform Mob | Sh: Repeat")});

            rows.add(new String[]{"HDR", "§d▸ " + tr("voxelshift.keys.sec_morph", "MORPH & STUDIO")});
            rows.add(new String[]{kM, tr("voxelshift.keys.m", "Morph Studio | Sh: Chimera Lab")});
            rows.add(new String[]{kN, tr("voxelshift.keys.n", "Absorb Target | Sh: Prev Form")});
            rows.add(new String[]{kComma, tr("voxelshift.keys.comma", "Quick Wheel | Sh: Rnd Chimera")});
            rows.add(new String[]{kB, tr("voxelshift.keys.b", "Mob Vision | Sh: Unmorph")});

            rows.add(new String[]{"HDR", "§e▸ " + tr("voxelshift.keys.sec_combat", "SKILLS, SWARM & BLOCK")});
            rows.add(new String[]{kZ, tr("voxelshift.keys.z", "Skill 1 / Swarm | Sh: Overdrive")});
            rows.add(new String[]{kX, tr("voxelshift.keys.x", "Skill 2 / Shatter | Sh: Carry")});
            rows.add(new String[]{kC, tr("voxelshift.keys.c", "Rotate / Variant | Sh: Evolve")});
            rows.add(new String[]{kV, tr("voxelshift.keys.v", "Lock Block / Camo | Sh: Angle")});

            rows.add(new String[]{"HDR", "§a▸ " + tr("voxelshift.keys.sec_extra", "EMOTES & INTERFACE")});
            rows.add(new String[]{kPeriod, tr("voxelshift.keys.period", "Mob Voice | Sh: Spawn Decoy")});
            rows.add(new String[]{kSlash, tr("voxelshift.keys.slash", "Emote Wheel | Sh: Echo Replay")});
            rows.add(new String[]{kU, tr("voxelshift.keys.u", "Cycle Key Guide HUD")});
            rows.add(new String[]{kHud, tr("voxelshift.keys.hud", "Hide / Show All Morph HUD")});

            int h = 17 + rows.size() * 10 + 12;
            drawCard(g, x, y, w, h, EssentialUiTheme.ACCENT_COBALT);
            String title = "§b⌨ §l" + tr("voxelshift.keys.title_full", "VOXELSHIFT KEY GUIDE");
            g.text(font, title, x + 7, y + 4, EssentialUiTheme.TEXT_PRIMARY);
            g.fill(x + 5, y + 14, x + w - 5, y + 15, EssentialUiTheme.BORDER_SUBTLE);

            int cy = y + 17;
            for (String[] row : rows) {
                if ("HDR".equals(row[0])) {
                    g.text(font, row[1], x + 7, cy + 1, 0xFFFFFFFF);
                } else {
                    String badge = "[" + row[0] + "]";
                    int bw = Math.max(26, font.width(badge) + 4);
                    g.fill(x + 7, cy, x + 7 + bw, cy + 9, 0xCC1E2B42);
                    g.centeredText(font, "§e" + badge, x + 7 + bw / 2, cy + 1, 0xFFFFFFFF);
                    g.text(font, trim(font, "§f" + row[1], w - bw - 16), x + 11 + bw, cy + 1, EssentialUiTheme.TEXT_SECONDARY);
                }
                cy += 10;
            }
            String footer = "§7[" + kU + "] " + tr("voxelshift.keys.hint_cycle", "Hide / Compact");
            g.centeredText(font, footer, x + w / 2, y + h - 10, EssentialUiTheme.TEXT_MUTED);
            g.pose().popMatrix();
            return;
        }

        float scale = 0.72F;
        g.pose().pushMatrix();
        g.pose().scale(scale, scale);

        int vw = (int) (g.guiWidth() / scale);
        int w = 186;
        int x = vw - w - 8;
        int y = 8;

        LivingEntity looked = ClientMorphBridge.findLookTarget(EntityTargetHelper.DEFAULT_TOOL_RANGE);
        boolean possessing = PossessionManager.isPossessing(mc.player.getUUID());
        boolean isBossTarget = looked instanceof EnderDragon || looked instanceof WitherBoss || looked instanceof Warden;

        String header;
        int accent;
        List<String> lines = new ArrayList<>(5);

        if (looked != null) {
            accent = isBossTarget ? EssentialUiTheme.ACCENT_GOLD : EssentialUiTheme.ACCENT_COBALT;
            header = (isBossTarget ? "§6♛ " : "§a◎ ") + trim(font, looked.getName().getString(), w - 26);
            lines.add("§e[" + kH + "] §f" + tr("voxelshift.keys.short.swap", "Swap")
                    + "  §7[Sh+" + kH + "] " + tr("voxelshift.keys.short.body", "Body+Pos"));
            lines.add("§e[" + kJ + "] §f" + tr(possessing ? "voxelshift.keys.short.eject" : "voxelshift.keys.short.possess", possessing ? "Eject" : "Possess")
                    + "  §7[Sh+" + kJ + "] " + tr("voxelshift.keys.short.disguise", "Disguise"));
            lines.add("§e[" + kK + "] §f" + tr("voxelshift.keys.short.ride", "Ride")
                    + "  §7[Sh+" + kK + "] " + tr("voxelshift.keys.short.fuse", "Fuse"));
            lines.add("§e[" + kL + "] §f" + tr("voxelshift.keys.short.transform", "Transform")
                    + "  §e[" + kN + "] §f" + tr("voxelshift.keys.short.absorb", "Copy"));
            lines.add("§e[" + kG + "] §f" + tr("voxelshift.keys.short.tools", "Tools")
                    + "  §7[Sh+" + kL + "] " + tr("voxelshift.keys.short.disguise", "Disguise"));
        } else if (possessing) {
            accent = EssentialUiTheme.ACCENT_PURPLE;
            header = "§d👁 " + trim(font, PossessionManager.getHostName(mc.player.getUUID()), w - 26);
            lines.add("§e[" + kZ + "/" + kX + "] §f" + tr("voxelshift.keys.short.skills", "Skills")
                    + "  §e[" + kJ + "] §d" + tr("voxelshift.keys.short.eject", "Eject"));
            lines.add("§e[" + kB + "] §f" + tr("voxelshift.keys.short.vision", "Vision")
                    + "  §e[" + kSlash + "] §f" + tr("voxelshift.keys.short.emote", "Emote"));
            lines.add("§e[" + kG + "] §f" + tr("voxelshift.keys.short.tools", "Tools")
                    + "  §7[Sh+" + kB + "] " + tr("voxelshift.keys.short.human", "Human"));
        } else if (data.mode() == MorphMode.SWARM) {
            accent = EssentialUiTheme.ACCENT_MINT;
            header = "§e✦ " + tr("voxelshift.keys.short.swarm", "Swarm");
            lines.add("§e[" + kZ + "] §f" + tr("voxelshift.keys.short.cube", "Cube")
                    + "  §e[" + kX + "] §f" + tr("voxelshift.keys.short.shatter", "Shatter"));
            lines.add("§e[" + kC + "] §f" + tr("voxelshift.keys.short.mode", "Auto/Man")
                    + "  §7[Sh+" + kB + "] " + tr("voxelshift.keys.short.human", "Human"));
            lines.add("§e[" + kG + "] §f" + tr("voxelshift.keys.short.tools", "Tools")
                    + "  §e[" + kM + "] §f" + tr("voxelshift.keys.short.studio", "Studio"));
        } else if (data.isBlock()) {
            accent = EssentialUiTheme.ACCENT_COBALT_HI;
            header = "§b■ " + trim(font, data.blockState().getBlock().getName().getString(), w - 24);
            lines.add("§e[" + kV + "] §f" + tr("voxelshift.keys.short.lock", "Lock")
                    + "  §7[Sh+" + kV + "] " + tr("voxelshift.keys.short.angle", "Angle"));
            lines.add("§e[" + kC + "] §f" + tr("voxelshift.keys.short.rotate", "Rot 90°")
                    + "  §e[" + kZ + "] §f" + tr("voxelshift.keys.short.skills", "Skills"));
            lines.add("§e[" + kG + "] §f" + tr("voxelshift.keys.short.tools", "Tools")
                    + "  §7[Sh+" + kB + "] " + tr("voxelshift.keys.short.human", "Human"));
        } else if (data.isMob()) {
            accent = EssentialUiTheme.ACCENT_PURPLE;
            header = "§d✦ " + tr("voxelshift.keys.title_compact", "VoxelShift Keys");
            lines.add("§e[" + kZ + "/" + kX + "] §f" + tr("voxelshift.keys.short.skills", "Skills")
                    + "  §e[" + kC + "] §f" + tr("voxelshift.keys.short.variant", "Variant"));
            lines.add("§e[" + kB + "] §f" + tr("voxelshift.keys.short.vision", "Vision")
                    + "  §e[" + kSlash + "] §f" + tr("voxelshift.keys.short.emote", "Emote"));
            lines.add("§e[" + kG + "] §f" + tr("voxelshift.keys.short.tools", "Tools")
                    + "  §7[Sh+" + kB + "] " + tr("voxelshift.keys.short.human", "Human"));
        } else {
            accent = EssentialUiTheme.ACCENT_COBALT;
            header = "§b⌨ " + tr("voxelshift.keys.title_compact", "VoxelShift Keys");
            lines.add("§e[" + kM + "] §f" + tr("voxelshift.keys.short.studio", "Studio")
                    + "  §7[Sh+" + kM + "] " + tr("voxelshift.keys.short.chimera", "Chimera"));
            lines.add("§e[" + kG + "] §f" + tr("voxelshift.keys.short.tools", "Tools")
                    + "  §e[" + kZ + "] §f" + tr("voxelshift.keys.short.swarm", "Swarm"));
            lines.add("§e[" + kN + "] §f" + tr("voxelshift.keys.short.absorb", "Copy")
                    + "  §e[" + kComma + "] §f" + tr("voxelshift.keys.short.wheel", "Wheel"));
            lines.add("§7[" + kH + "/" + kJ + "/" + kK + "] " + tr("voxelshift.keys.short.aim_hint", "Aim Mob/Boss"));
        }

        int h = 16 + lines.size() * 10 + 11;
        drawCard(g, x, y, w, h, accent);
        g.text(font, header, x + 7, y + 4, EssentialUiTheme.TEXT_PRIMARY);
        int ly = y + 15;
        for (String line : lines) {
            g.text(font, trim(font, line, w - 12), x + 7, ly, 0xFFE2EAF4);
            ly += 10;
        }
        g.text(font, "§3[" + kU + "] §7" + tr("voxelshift.keys.hint_expand", "Full Key Guide"), x + 7, y + h - 10, EssentialUiTheme.TEXT_MUTED);
        g.pose().popMatrix();
    }

    private static String tr(String key, String fallback) {
        String s = I18n.get(key);
        return (s != null && !s.equals(key)) ? s : fallback;
    }

    private static String keyTag(KeyMapping km, String fallback) {
        if (km == null) return fallback;
        try {
            String raw = km.getTranslatedKeyMessage().getString();
            if (raw == null || raw.isBlank()) return fallback;
            String low = raw.toLowerCase(Locale.ROOT);
            if (low.contains("right alt")) return "R-Alt";
            if (low.contains("left alt")) return "L-Alt";
            if (raw.length() == 1) return raw.toUpperCase(Locale.ROOT);
            if (raw.length() > 6) return raw.substring(0, 6);
            return raw;
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static void drawCard(GuiGraphicsExtractor g, int x, int y, int w, int h, int accentColor) {
        EssentialUiTheme.drawBeveledRect(g, x, y, w, h, EssentialUiTheme.SURFACE_WINDOW, EssentialUiTheme.BORDER_SUBTLE);
        g.fill(x + 1, y + 2, x + 3, y + h - 2, accentColor);
        g.fill(x + 2, y + 1, x + w - 2, y + 2, EssentialUiTheme.TOP_SHEEN);
    }

    private static void drawSkillBar(
            GuiGraphicsExtractor g, Font font,
            int x, int y, int w,
            String keyLabel, String skillName,
            int cdTicks, int maxCdTicks, int readyColor
    ) {
        g.fill(x, y, x + w, y + 12, 0xAA141D2B);
        if (cdTicks <= 0) {
            g.fill(x, y + 10, x + w, y + 12, readyColor);
            g.text(font, "§e[" + keyLabel + "] §f" + trim(font, skillName, w - 34), x + 3, y + 1, 0xFFFFFFFF);
        } else {
            float frac = 1.0F - Math.min(1.0F, (float) cdTicks / Math.max(1, maxCdTicks));
            int fillW = (int) (w * frac);
            g.fill(x, y + 10, x + fillW, y + 12, 0xFFFFB020);
            String cdText = String.format(Locale.US, "%.1fs", cdTicks / 20.0F);
            g.text(font, "§7[" + keyLabel + "] " + trim(font, skillName, w - 52), x + 3, y + 1, 0xFFAAAAAA);
            g.text(font, "§c" + cdText, x + w - font.width(cdText) - 3, y + 1, 0xFFFFFFFF);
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
