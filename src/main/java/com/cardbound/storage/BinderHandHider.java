package com.cardbound.storage;

import com.cardbound.Cardbound;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** While the binder screen is up, the book is on the screen, so the closed one in the first-person hand is not drawn (it would be two books). */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, value = Dist.CLIENT)
public final class BinderHandHider {
    private BinderHandHider() {}

    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        if (Minecraft.getInstance().screen instanceof BinderScreen && e.getItemStack().getItem() instanceof BinderItem) e.setCanceled(true);
    }
}
