package com.darkhunter.voxelshift.client;

import com.darkhunter.voxelshift.network.VoxelShiftForgeNetwork;
import com.darkhunter.voxelshift.platform.VoxelShiftPlatform;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class VoxelShiftClient {
    public static void registerForge(IEventBus modBus) {
        VoxelShiftPlatform.initClient(VoxelShiftForgeNetwork::sendAction);
        modBus.addListener((FMLClientSetupEvent e) -> {
            for (KeyBinding km : VoxelShiftClientCommon.createKeys()) {
                ClientRegistry.registerKeyBinding(km);
            }
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) {
                VoxelShiftClientCommon.onClientTick(Minecraft.getInstance());
            }
        });
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggedOutEvent e) -> VoxelShiftClientCommon.onDisconnect());
    }
}
