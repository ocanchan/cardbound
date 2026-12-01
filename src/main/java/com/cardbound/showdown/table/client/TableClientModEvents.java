package com.cardbound.showdown.table.client;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "cardbound", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TableClientModEvents {
    private TableClientModEvents() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        TableAnimations.register();
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(TableInput.LOCK);
        e.register(TableInput.FORFEIT);
    }

    /** The card backs are baked from the framework's designs: bake them again after a resource reload. */
    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent e) {
        e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm -> TableBacks.clear());
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent e) {
        e.registerAboveAll("table_hud", TableHud::render);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            EntityRenderer<? extends Player> r = e.getSkin(skin);
            if (r instanceof PlayerRenderer pr) pr.addLayer(new FanLayer(pr));
        }
    }
}
