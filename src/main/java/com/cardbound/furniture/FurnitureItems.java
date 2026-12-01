package com.cardbound.furniture;

import com.cardbound.Cardbound;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The binder furniture: {@code cardbound:binder_shelf} (holds 4 binders) and {@code cardbound:binder_lectern} (one binder, open, with its cards) and {@code cardbound:<wood>_deck_stand} (4 deck boxes on display, 11 woods).
 * Registered from the Cardbound constructor. Docs: docs/BINDER_FURNITURE.md.
 */
public final class FurnitureItems {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Cardbound.MOD_ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Cardbound.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Cardbound.MOD_ID);

    /** All furniture items, in creative-tab order. */
    public static final List<RegistryObject<Item>> ALL_ITEMS = new ArrayList<>();

    public static final RegistryObject<Block> SHELF = BLOCKS.register("binder_shelf", () -> new BinderShelfBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).noOcclusion()));
    public static final RegistryObject<Block> LECTERN = BLOCKS.register("binder_lectern", () -> new BinderLecternBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).noOcclusion()));

    /** The 11 woods of the deck stand, as in the card displays: {@code cardbound:<wood>_deck_stand}. */
    public static final String[] STAND_WOODS = {"oak", "birch", "spruce", "jungle", "dark_oak", "acacia", "warped", "crimson", "mangrove", "cherry", "bamboo"};
    public static final List<RegistryObject<Block>> DECK_STANDS = new ArrayList<>();

    static {
        ALL_ITEMS.add(ITEMS.register("binder_shelf", () -> new BlockItem(SHELF.get(), new Item.Properties())));
        ALL_ITEMS.add(ITEMS.register("binder_lectern", () -> new BlockItem(LECTERN.get(), new Item.Properties())));
        for (String wood : STAND_WOODS) {
            String name = wood + "_deck_stand";
            RegistryObject<Block> b = BLOCKS.register(name, () -> new DeckStandBlock(
                    BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5f).sound(SoundType.WOOD).noOcclusion()));
            DECK_STANDS.add(b);
            ALL_ITEMS.add(ITEMS.register(name, () -> new BlockItem(b.get(), new Item.Properties())));
        }
    }

    public static final RegistryObject<BlockEntityType<BinderShelfBlockEntity>> SHELF_BE = BLOCK_ENTITIES.register("binder_shelf",
            () -> BlockEntityType.Builder.of(BinderShelfBlockEntity::new, SHELF.get()).build(null));
    public static final RegistryObject<BlockEntityType<BinderLecternBlockEntity>> LECTERN_BE = BLOCK_ENTITIES.register("binder_lectern",
            () -> BlockEntityType.Builder.of(BinderLecternBlockEntity::new, LECTERN.get()).build(null));

    public static final RegistryObject<BlockEntityType<DeckStandBlockEntity>> DECK_STAND_BE = BLOCK_ENTITIES.register("deck_stand",
            () -> BlockEntityType.Builder.of(DeckStandBlockEntity::new, DECK_STANDS.stream().map(RegistryObject::get).toArray(Block[]::new)).build(null));

    private FurnitureItems() {}

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
    }
}
