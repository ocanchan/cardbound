package com.cardbound.furniture.client;

import com.cardbound.Cardbound;
import com.cardbound.furniture.FurnitureItems;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FurnitureClientSetup {
    private FurnitureClientSetup() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(FurnitureItems.SHELF_BE.get(), BinderShelfRenderer::new);
        e.registerBlockEntityRenderer(FurnitureItems.LECTERN_BE.get(), BinderLecternRenderer::new);
        e.registerBlockEntityRenderer(FurnitureItems.DECK_STAND_BE.get(), DeckStandRenderer::new);
    }
}
