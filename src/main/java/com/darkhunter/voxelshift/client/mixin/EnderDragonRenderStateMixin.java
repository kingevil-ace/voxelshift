package com.darkhunter.voxelshift.client.mixin;

import com.darkhunter.voxelshift.client.render.EntityDisguiseStateAccess;
import com.darkhunter.voxelshift.morph.EntityDisguiseData;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.UUID;

@Mixin(EnderDragonRenderState.class)
public class EnderDragonRenderStateMixin implements EntityDisguiseStateAccess {
    @Unique private UUID voxelshift$entityUuid;
    @Unique private EntityDisguiseData voxelshift$entityDisguise = EntityDisguiseData.NONE;
    @Unique private Identifier voxelshift$skinImprintTexture;
    @Unique private BlockPos voxelshift$entityBlockPos = BlockPos.ZERO;
    @Unique private float voxelshift$mobAttackAnim;
    @Unique private boolean voxelshift$mobAggressive;
    @Unique private boolean voxelshift$mobAirborne = true;
    @Unique private boolean voxelshift$mobBaby;
    @Unique private float voxelshift$liveYaw;

    @Override public UUID voxelshift$getEntityUuid() { return voxelshift$entityUuid; }
    @Override public void voxelshift$setEntityUuid(UUID uuid) { this.voxelshift$entityUuid = uuid; }

    @Override public EntityDisguiseData voxelshift$getEntityDisguise() { return voxelshift$entityDisguise; }
    @Override public void voxelshift$setEntityDisguise(EntityDisguiseData data) {
        this.voxelshift$entityDisguise = data == null ? EntityDisguiseData.NONE : data;
    }

    @Override public Identifier voxelshift$getSkinImprintTexture() { return voxelshift$skinImprintTexture; }
    @Override public void voxelshift$setSkinImprintTexture(Identifier texture) { this.voxelshift$skinImprintTexture = texture; }

    @Override public BlockPos voxelshift$getEntityBlockPos() { return voxelshift$entityBlockPos; }
    @Override public void voxelshift$setEntityBlockPos(BlockPos pos) {
        this.voxelshift$entityBlockPos = pos == null ? BlockPos.ZERO : pos;
    }

    @Override public float voxelshift$getMobAttackAnim() { return voxelshift$mobAttackAnim; }
    @Override public boolean voxelshift$isMobAggressive() { return voxelshift$mobAggressive; }
    @Override public boolean voxelshift$isMobAirborne() { return voxelshift$mobAirborne; }
    @Override public boolean voxelshift$isMobBaby() { return voxelshift$mobBaby; }
    @Override public void voxelshift$setMobAnimFlags(float attackAnim, boolean aggressive, boolean airborne, boolean baby) {
        this.voxelshift$mobAttackAnim = attackAnim;
        this.voxelshift$mobAggressive = aggressive;
        this.voxelshift$mobAirborne = airborne;
        this.voxelshift$mobBaby = baby;
    }

    @Override public float voxelshift$getLiveYaw() { return voxelshift$liveYaw; }
    @Override public void voxelshift$setLiveYaw(float yaw) { this.voxelshift$liveYaw = yaw; }
}
