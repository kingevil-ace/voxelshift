package com.darkhunter.voxelshift;

import com.darkhunter.voxelshift.client.VoxelShiftClient;
import com.darkhunter.voxelshift.command.VoxelShiftCommands;
import com.darkhunter.voxelshift.morph.MorphManager;
import com.darkhunter.voxelshift.network.VoxelShiftForgeNetwork;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(VoxelShiftMod.MOD_ID)
public class VoxelShiftMod {
    public static final String MOD_ID = "voxelshift";

    public VoxelShiftMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        VoxelShiftForgeNetwork.register();
        VoxelShiftPlatform.initServer(VoxelShiftForgeNetwork::sendSync);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            VoxelShiftClient.registerForge(modBus);
        }

        IEventBus bus = MinecraftForge.EVENT_BUS;
        bus.addListener((RegisterCommandsEvent e) -> VoxelShiftCommands.register(e.getDispatcher()));
        bus.addListener((TickEvent.PlayerTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END && e.player instanceof ServerPlayerEntity) {
                MorphManager.tickServerPlayer((ServerPlayerEntity) e.player);
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getPlayer() instanceof ServerPlayerEntity) {
                ServerPlayerEntity sp = (ServerPlayerEntity) e.getPlayer();
                if (sp.getServer() != null) {
                    sp.getServer().execute(() -> MorphManager.syncAllToJoining(sp));
                }
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getPlayer() instanceof ServerPlayerEntity) {
                MorphManager.clearServerPlayer(e.getPlayer().getUUID());
            }
        });
    }
}
