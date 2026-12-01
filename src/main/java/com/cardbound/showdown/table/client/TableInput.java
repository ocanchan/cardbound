package com.cardbound.showdown.table.client;

import com.cardbound.showdown.table.TableMode;
import com.cardbound.showdown.table.net.TableNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Input while seated at the table. Scroll picks a card from your hand, right-click puts it face down on the slot you look at
 * (Slot 1 or Slot 2), left-click takes it back, R locks the lineup in. The server checks everything.
 */
@Mod.EventBusSubscriber(modid = "cardbound", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TableInput {
    public static final KeyMapping LOCK = new KeyMapping("key.cardboundshowdown.lock", InputConstants.KEY_R, "key.categories.cardboundshowdown");
    /** Unbound by default. Press twice within 3 seconds to forfeit the match. */
    public static final KeyMapping FORFEIT = new KeyMapping("key.cardboundshowdown.forfeit", InputConstants.UNKNOWN.getValue(), "key.categories.cardboundshowdown");
    private static long forfeitArmed;

    private TableInput() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        TableAnimations.tick(mc);
        TableClient.tick(mc);
        if (mc.player == null || mc.level == null || !TableClient.active() || !TableGeometry.refresh(mc.level)) {
            TableClient.hover = -1;
            return;
        }
        Vec3 eye = mc.player.getEyePosition(1f), look = mc.player.getViewVector(1f);
        TableClient.hover = TableGeometry.hit(eye, look);

        while (LOCK.consumeClick()) {
            if (mc.screen == null) TableClient.lock();
        }
        while (FORFEIT.consumeClick()) {
            long now = mc.level.getGameTime();
            if (now <= forfeitArmed) {
                TableClient.forfeit();
                forfeitArmed = 0;
            } else {
                forfeitArmed = now + 60;
                mc.gui.setOverlayMessage(Component.literal("Press again to forfeit"), false);
            }
        }
    }

    @SubscribeEvent
    public static void onInteract(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !TableClient.active() || TableClient.finished) return;
        if (e.isUseItem()) {
            e.setCanceled(true);
            e.setSwingHand(false);
            if (!TableClient.canSelect()) return;
            int slot = TableClient.hover == 0 || TableClient.hover == 1 ? TableClient.hover : -1;
            if (slot < 0 && TableClient.hover == TableGeometry.HIT_MY_DECK) slot = TableClient.placed[0] < 0 ? 0 : TableClient.placed[1] < 0 ? 1 : -1;
            if (slot < 0) return;
            TableClient.place(slot);
            TableAnimations.play(mc.player, TableMode.ANIM_PLACE);
            TableNetwork.CHANNEL.sendToServer(new TableNetwork.AnimRequest(TableMode.ANIM_PLACE));
        } else if (e.isAttack()) {
            e.setCanceled(true);
            e.setSwingHand(false);
            if (TableClient.canSelect() && (TableClient.hover == 0 || TableClient.hover == 1)) TableClient.take(TableClient.hover);
        }
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !TableClient.canSelect() || TableClient.hand.isEmpty()) return;
        e.setCanceled(true);                                   // no hotbar scrolling while a lineup is being chosen
        int dir = e.getScrollDelta() > 0 ? -1 : 1;
        int next = TableClient.firstUnplaced(TableClient.selected + dir, dir);
        if (next >= 0) TableClient.selected = next;
    }
}
