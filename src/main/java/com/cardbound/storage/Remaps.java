package com.cardbound.storage;

import com.cardbound.Cardbound;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.MissingMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Worlds and servers that had Cardbound Showdown's {@code cardboundshowdown:universal_deckbox} get the Deck Box instead of losing it. */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID)
public final class Remaps {
    private Remaps() {}

    @SubscribeEvent
    public static void items(MissingMappingsEvent e) {
        if (e.getKey() != ForgeRegistries.Keys.ITEMS) return;
        for (MissingMappingsEvent.Mapping<net.minecraft.world.item.Item> m : e.getMappings(ForgeRegistries.Keys.ITEMS, "cardboundshowdown")) {
            ResourceLocation k = m.getKey();
            if (k.getPath().equals("universal_deckbox")) m.remap(CardItems.DECK_BOX.get());
        }
    }
}
