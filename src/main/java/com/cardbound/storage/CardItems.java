package com.cardbound.storage;

import com.cardbound.Cardbound;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The framework's card storage items: {@code cardbound:deck_box}, {@code cardbound:binder} and {@code cardbound:blank_binder}. */
public final class CardItems {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Cardbound.MOD_ID);

    public static final RegistryObject<Item> DECK_BOX = ITEMS.register("deck_box",
            () -> new DeckBoxItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> BINDER = ITEMS.register("binder",
            () -> new BinderItem(new Item.Properties().stacksTo(1)));

    /** The blank binder: no theme, no emblem, holds ANY item (not only cards). Dyeable like the others. */
    public static final RegistryObject<Item> BLANK_BINDER = ITEMS.register("blank_binder",
            () -> new BinderItem(new Item.Properties().stacksTo(1), StorageRules.ANY_ITEM, 0x6B6258));

    private CardItems() {}

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener(CardItems::commonSetup);
    }

    /** A water cauldron washes the dye off, like leather armour. */
    private static void commonSetup(FMLCommonSetupEvent e) {
        e.enqueueWork(() -> {
            CauldronInteraction.WATER.put(DECK_BOX.get(), CardDyes.WASH);
            CauldronInteraction.WATER.put(BINDER.get(), CardDyes.WASH);
            CauldronInteraction.WATER.put(BLANK_BINDER.get(), CardDyes.WASH);
        });
    }
}
