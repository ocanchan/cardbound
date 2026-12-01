package com.cardbound.slab;

import com.cardbound.Cardbound;
import com.cardbound.slab.station.GradingStationBlock;
import com.cardbound.slab.station.GradingStationBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The framework's items, block and block entity. Registered from the Cardbound constructor. */
public final class SlabItems {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Cardbound.MOD_ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Cardbound.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Cardbound.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Cardbound.MOD_ID);

    /** {@code cardbound:slab}: a graded card in a slab. Made by {@link Slabs}, not craftable. */
    public static final RegistryObject<Item> SLAB = ITEMS.register("slab", () -> new SlabItem(new Item.Properties().stacksTo(1)));
    /** {@code cardbound:slab_case}: the supply the Grading Station uses up. */
    public static final RegistryObject<Item> SLAB_CASE = ITEMS.register("slab_case", () -> new SlabCaseItem(new Item.Properties()));

    /** {@code cardbound:grading_station}: seals a graded card in a slab. */
    public static final RegistryObject<Block> STATION = BLOCKS.register("grading_station", () -> new GradingStationBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5f).sound(SoundType.WOOD)
                    .noOcclusion().isViewBlocking((st, l, p) -> false).isSuffocating((st, l, p) -> false)   // a low table: not a full cube
                    .lightLevel(st -> st.getValue(GradingStationBlock.LIT) ? 9 : 0)));
    public static final RegistryObject<Item> STATION_ITEM = ITEMS.register("grading_station", () -> new BlockItem(STATION.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<GradingStationBlockEntity>> STATION_BE = BLOCK_ENTITIES.register("grading_station",
            () -> BlockEntityType.Builder.of(GradingStationBlockEntity::new, STATION.get()).build(null));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.cardbound"))
            .icon(() -> new ItemStack(STATION_ITEM.get()))
            .displayItems((params, out) -> {
                out.accept(STATION_ITEM.get());
                out.accept(SLAB_CASE.get());
                out.accept(com.cardbound.storage.CardItems.DECK_BOX.get());
                for (String set : com.cardbound.sets.SetCards.SETS) out.accept(com.cardbound.storage.DeckBoxItem.of(set));
                out.accept(com.cardbound.storage.CardItems.BINDER.get());
                out.accept(com.cardbound.storage.CardItems.BLANK_BINDER.get());
                com.cardbound.display.DisplayItems.ALL_ITEMS.forEach(i -> out.accept(i.get()));
                com.cardbound.furniture.FurnitureItems.ALL_ITEMS.forEach(i -> out.accept(i.get()));
                com.cardbound.sets.SetItems.PACKS.values().forEach(i -> out.accept(i.get()));
                out.accept(com.cardbound.carddef.CardCarriers.MYSTERY_BOOSTER.get());
                out.accept(com.cardbound.carddef.CardCarriers.MYSTERY_BOX.get());
                com.cardbound.sets.SetItems.BOXES.values().forEach(i -> out.accept(i.get()));
                com.cardbound.sets.SetItems.BINDERS.values().forEach(i -> out.accept(i.get()));
                com.cardbound.carddef.CardCarriers.creativeStacks().forEach(out::accept);   // definition-based cards and boosters with no original item
                com.cardbound.sets.SetItems.CARDS.values().forEach(i -> out.accept(i.get()));
                com.cardbound.sets.SetItems.LOCATIONS.values().forEach(i -> out.accept(i.get()));
            })
            .build());

    private SlabItems() {}

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
    }
}
