package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.DisguiseCrosshairHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugEntryLookingAt;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(DebugEntryLookingAt.class)
public abstract class DebugEntryLookingAtMixin {

    @Shadow
    public abstract Identifier group();

    @Inject(method = "display", at = @At("HEAD"), cancellable = true)
    private void voxelshift$spoofTargetedBlock(
            DebugScreenDisplayer displayer,
            Level serverOrClientLevel,
            LevelChunk clientChunk,
            LevelChunk serverChunk,
            CallbackInfo ci
    ) {
        Object self = this;
        if (!(self instanceof DebugEntryLookingAt.BlockStateInfo) && !(self instanceof DebugEntryLookingAt.BlockTagInfo)) {
            return;
        }

        Entity camera = Minecraft.getInstance().getCameraEntity();
        DisguiseCrosshairHelper.LookedAtDisguise hit = DisguiseCrosshairHelper.findLookedAtDisguisedPlayer(camera, 20.0);
        if (hit == null || !hit.data().isBlock()) return;

        BlockState disguisedState = hit.data().blockState();
        BlockPos pos = hit.displayPos();
        List<String> lines = new ArrayList<>();

        if (self instanceof DebugEntryLookingAt.BlockStateInfo) {
            lines.add(ChatFormatting.UNDERLINE + "Targeted Block: " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
            lines.add(disguisedState.typeHolder().getRegisteredName());
            disguisedState.getValues().forEach(pv -> lines.add(voxelshift$formatProperty(pv)));
        } else {
            DebugEntryLookingAt.addTagEntries(lines, disguisedState);
        }

        displayer.addToGroup(this.group(), lines);
        ci.cancel();
    }

    private static String voxelshift$formatProperty(Property.Value<?> pv) {
        String val = pv.valueName();
        if (Boolean.TRUE.equals(pv.value())) {
            val = ChatFormatting.GREEN + val;
        } else if (Boolean.FALSE.equals(pv.value())) {
            val = ChatFormatting.RED + val;
        }
        return pv.property().getName() + ": " + val;
    }
}
