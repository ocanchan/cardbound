package com.cardbound.storage;

import com.cardbound.Cardbound;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Recipe viewers (EMI, JEI) put a search box and item lists on top of container screens and take mouse clicks first. Over the binder's own column
 * (the book and the tray) the click now goes to the binder before they see it, so a click on the hotbar picks that slot and never the search box.
 * Beside that column the viewer works as usual (its list and search box stay clickable).
 */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, value = Dist.CLIENT)
public final class BinderInputGuard {
    private BinderInputGuard() {}

    private static BinderScreen binder(net.minecraft.client.gui.screens.Screen s, double x, double y) {
        return s instanceof BinderScreen b && b == Minecraft.getInstance().screen && b.ownsPoint(x, y) ? b : null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void pressed(ScreenEvent.MouseButtonPressed.Pre e) {
        BinderScreen b = binder(e.getScreen(), e.getMouseX(), e.getMouseY());
        if (b != null && b.mouseClicked(e.getMouseX(), e.getMouseY(), e.getButton())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void released(ScreenEvent.MouseButtonReleased.Pre e) {
        BinderScreen b = binder(e.getScreen(), e.getMouseX(), e.getMouseY());
        if (b != null && b.mouseReleased(e.getMouseX(), e.getMouseY(), e.getButton())) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void dragged(ScreenEvent.MouseDragged.Pre e) {
        BinderScreen b = binder(e.getScreen(), e.getMouseX(), e.getMouseY());
        if (b != null && b.mouseDragged(e.getMouseX(), e.getMouseY(), e.getMouseButton(), e.getDragX(), e.getDragY())) e.setCanceled(true);
    }
}
