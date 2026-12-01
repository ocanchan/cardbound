package com.cardbound.data;

import com.cardbound.Cardbound;
import com.cardbound.net.DataSyncPacket;
import com.cardbound.net.FrameworkNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID)
public final class DataEvents {
    private DataEvents() {}

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent e) {
        e.addListener(new FrameworkData.AbilityLoader());
        e.addListener(new FrameworkData.CardLoader());
        e.addListener(new FrameworkData.DefLoader());
    }

    /** Fires when a player joins and after /reload: send the freshly loaded data to the client(s). */
    @SubscribeEvent
    public static void onSync(OnDatapackSyncEvent e) {
        java.util.List<DataSyncPacket> parts = DataSyncPacket.split(FrameworkData.SERVER.toSyncJson());
        if (e.getPlayer() != null) for (DataSyncPacket pkt : parts) FrameworkNetwork.sendTo(e.getPlayer(), pkt);
        else for (ServerPlayer p : e.getPlayerList().getPlayers()) for (DataSyncPacket pkt : parts) FrameworkNetwork.sendTo(p, pkt);
    }
}
