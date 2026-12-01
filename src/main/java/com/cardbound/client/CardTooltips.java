package com.cardbound.client;

import com.cardbound.Cardbound;
import com.cardbound.card.CardInfo;
import com.cardbound.card.CardProviders;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Every card item, anywhere (inventory, chests, creative tab, hotbar), shows "rarity code . strength" and its set right under its name,
 * the same lines as the binder and pack opening hover ({@link CardInfo}).
 */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, value = Dist.CLIENT)
public final class CardTooltips {
    private CardTooltips() {}

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent e) {
        if (CardInfo.isBuilding() || e.getItemStack().isEmpty() || !CardProviders.isCard(e.getItemStack())) return;
        List<Component> tip = e.getToolTip();
        tip.addAll(Math.min(1, tip.size()), CardInfo.headerLines(e.getItemStack()));
    }
}
