package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.DisguiseCrosshairHelper;
import net.minecraft.client.gui.components.debug.DebugEntryLookingAtEntity;
import net.minecraft.client.gui.components.debug.DebugEntryLookingAtEntityTags;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(DebugEntryLookingAtEntityTags.class)
public abstract class DebugEntryLookingAtEntityTagsMixin {

    @Inject(method = "display", at = @At("HEAD"), cancellable = true)
    private void voxelshift$spoofEntityTags(
            DebugScreenDisplayer displayer,
            Level serverOrClientLevel,
            LevelChunk clientChunk,
            LevelChunk serverChunk,
            CallbackInfo ci
    ) {
        DisguiseCrosshairHelper.LookedAtDisguise hit = DisguiseCrosshairHelper.findCrosshairDisguisedPlayer();
        if (hit == null) return;

        List<String> lines = new ArrayList<>();
        if (hit.data().isMob()) {
            EntityType<?> type = hit.data().resolveEntityType();
            if (type != null) {
                type.builtInRegistryHolder().tags().forEach(tag -> lines.add("#" + tag.location()));
            }
        }
        displayer.addToGroup(DebugEntryLookingAtEntity.GROUP, lines);
        ci.cancel();
    }
}
