package com.cardbound.showdown.provider;

import com.cardbound.showdown.Showdown;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Showdown.MOD_ID)
public final class ShowdownDataEvents {
    private ShowdownDataEvents() {}

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent e) {
        e.addListener(new ShowdownData.Loader());
        e.addListener(new ShowdownLocations.Loader());
    }
}
