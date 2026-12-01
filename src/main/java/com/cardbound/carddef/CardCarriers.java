package com.cardbound.carddef;

import com.cardbound.Cardbound;
import com.cardbound.sets.BoosterBoxBlock;
import com.cardbound.sets.DataBoosterItem;
import com.cardbound.sets.MysteryBoosterItem;
import net.minecraft.world.item.BlockItem;
import com.cardbound.sets.SetBoosterBoxBlock;
import com.cardbound.sets.SetBoosterBoxBlockEntity;
import com.cardbound.sets.SetBoosterBoxItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import com.cardbound.sets.SetItems;
import com.cardbound.storage.DataBinderItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Registers the carrier items: one for unit cards, one for location cards, a generic booster pack and a generic set binder. Their content comes from data. */
public final class CardCarriers {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Cardbound.MOD_ID);

    public static final RegistryObject<Item> CARD = ITEMS.register("card", () -> new CardItem(CardKind.UNIT, new Item.Properties()));
    public static final RegistryObject<Item> LOCATION_CARD = ITEMS.register("location_card", () -> new CardItem(CardKind.LOCATION, new Item.Properties()));
    /** A booster pack of any set that has card definitions; its set is the {@code PackSet} tag. */
    public static final RegistryObject<Item> BOOSTER = ITEMS.register("booster", () -> new DataBoosterItem(new Item.Properties().stacksTo(16)));

    /** A binder for any set that has card definitions; its set is the {@code BinderSet} tag. */
    public static final RegistryObject<Item> SET_BINDER = ITEMS.register("set_binder", () -> new DataBinderItem(new Item.Properties().stacksTo(1)));

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Cardbound.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Cardbound.MOD_ID);

    /** A booster box for any set that has card definitions; its set is the {@code BoxSet} tag. */
    public static final RegistryObject<Block> SET_BOX_BLOCK = BLOCKS.register("set_booster_box", () -> new SetBoosterBoxBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0f).sound(SoundType.WOOL)));
    public static final RegistryObject<Item> SET_BOX = ITEMS.register("set_booster_box", () -> new SetBoosterBoxItem(SET_BOX_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<SetBoosterBoxBlockEntity>> SET_BOX_ENTITY = BLOCK_ENTITIES.register("set_booster_box",
            () -> BlockEntityType.Builder.of(SetBoosterBoxBlockEntity::new, SET_BOX_BLOCK.get()).build(null));

    /** A booster pack with cards from every set, add-ons included. */
    public static final RegistryObject<Item> MYSTERY_BOOSTER = ITEMS.register("mystery_booster", () -> new MysteryBoosterItem(new Item.Properties().stacksTo(16)));
    /** The box of {@link #MYSTERY_BOOSTER} packs. */
    public static final RegistryObject<Block> MYSTERY_BOX_BLOCK = BLOCKS.register("mystery_booster_box", () -> new BoosterBoxBlock(
            () -> MYSTERY_BOOSTER.get(), BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0f).sound(SoundType.WOOL)));
    public static final RegistryObject<Item> MYSTERY_BOX = ITEMS.register("mystery_booster_box", () -> new BlockItem(MYSTERY_BOX_BLOCK.get(), new Item.Properties()));

    private CardCarriers() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
    }

    /**
     * What the creative tab shows for definition-based content: a card for every definition that has no original item of the same id
     * (those are already listed), and a generic booster for every set that has no original booster pack.
     */
    public static List<ItemStack> creativeStacks() {
        List<ItemStack> out = new ArrayList<>();
        for (CardDefinition d : CardDefinitions.all()) {
            if (ForgeRegistries.ITEMS.containsKey(d.id())) continue;
            out.add(CardItem.create(d));
        }
        TreeSet<String> sets = new TreeSet<>(CardDefinitions.sets());
        for (String set : sets) {
            if (CardDefinitions.ofSet(set, CardKind.UNIT).isEmpty()) continue;
            if (!SetItems.PACKS.containsKey(set)) out.add(DataBoosterItem.of(set));
            if (!SetItems.BOXES.containsKey(set)) out.add(SetBoosterBoxItem.of(set));
            if (!SetItems.BINDERS.containsKey(set)) out.add(DataBinderItem.of(set));
        }
        return out;
    }
}
