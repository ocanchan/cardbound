package com.cardbound.display.client;

import com.cardbound.Cardbound;
import com.cardbound.display.DisplayItems;
import net.minecraftforge.api.distmarker.Dist;
import com.cardbound.display.PlaymatBlock;
import com.cardbound.storage.CardDyeable;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class DisplayClientSetup {
    private DisplayClientSetup() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(DisplayItems.DISPLAY_BE.get(), CardDisplayRenderer::new);
    }

    /** Playmat tint: layer 0 is the mat (the dye colour), layer 1 the outlines (dark on a bright mat, bright on a dark one). */
    @SubscribeEvent
    public static void blockColors(RegisterColorHandlersEvent.Block e) {
        e.register((state, level, pos, i) -> {
            int c = PlaymatBlock.colorAt(level, pos);
            return i == 0 ? c : PlaymatBlock.outlineFor(c);
        }, DisplayItems.PLAYMAT.get());
    }

    @SubscribeEvent
    public static void itemColors(RegisterColorHandlersEvent.Item e) {
        e.register((stack, i) -> {
            int c = ((CardDyeable) stack.getItem()).getColor(stack);
            return i == 0 ? c : PlaymatBlock.outlineFor(c);
        }, DisplayItems.PLAYMAT_ITEM.get());
    }
}
