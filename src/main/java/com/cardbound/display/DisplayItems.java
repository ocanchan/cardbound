package com.cardbound.display;

import com.cardbound.Cardbound;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The framework's card display blocks. All of them show any card from any {@link com.cardbound.card.CardProvider}, and graded slabs.
 * <ul>
 *   <li>{@code cardbound:card_stand}: a small easel for one card (the framework's own).</li>
 *   <li>{@code cardbound:<wood>_card_display}: a wall panel for six cards, 11 woods (the Buddycards card display, made provider-agnostic).</li>
 *   <li>{@code cardbound:playmat}: one player's half of a duel playmat: 2 play slots, a deck slot and half a location slot, cards lying flat. Dyeable cloth.</li>
 *   <li>{@code cardbound:fancy_playmat}: the same mat in navy and gold, not dyeable.</li>
 *   <li>{@code cardbound:overworld_playmat}, {@code nether_playmat}, {@code end_playmat}: the same mat in a set's look, not dyeable.</li>
 *   <li>{@code cardbound:<stone>_card_stand}: a stepped stand for twelve cards, 13 stones (the Buddycards card stand, made provider-agnostic).</li>
 * </ul>
 * Registered from the Cardbound constructor. Docs: docs/DISPLAYS.md.
 */
public final class DisplayItems {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Cardbound.MOD_ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Cardbound.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Cardbound.MOD_ID);

    private static final List<RegistryObject<Block>> ALL_BLOCKS = new ArrayList<>();
    /** Every display item, in creative-tab order: the easel, the wall displays, the stands. */
    public static final List<RegistryObject<Item>> ALL_ITEMS = new ArrayList<>();

    /** {@code cardbound:card_stand}: one card on an easel. */
    public static final RegistryObject<Block> STAND = block("card_stand", () -> new CardStandBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0f).sound(SoundType.WOOD).noOcclusion()));
    public static final RegistryObject<Item> STAND_ITEM = ALL_ITEMS.get(0);

    /** {@code cardbound:playmat}: one player's half of a dyeable duel playmat. */
    public static final RegistryObject<Block> PLAYMAT;
    public static final RegistryObject<Item> PLAYMAT_ITEM;

    /** {@code cardbound:fancy_playmat}: the same mat in navy and gold, a fixed look that cannot be dyed. */
    public static final RegistryObject<Block> FANCY_PLAYMAT;

    static {

        wall("oak", () -> Blocks.OAK_PLANKS);
        wall("birch", () -> Blocks.BIRCH_PLANKS);
        wall("spruce", () -> Blocks.SPRUCE_PLANKS);
        wall("jungle", () -> Blocks.JUNGLE_PLANKS);
        wall("dark_oak", () -> Blocks.DARK_OAK_PLANKS);
        wall("acacia", () -> Blocks.ACACIA_PLANKS);
        wall("warped", () -> Blocks.WARPED_PLANKS);
        wall("crimson", () -> Blocks.CRIMSON_PLANKS);
        wall("mangrove", () -> Blocks.MANGROVE_PLANKS);
        wall("cherry", () -> Blocks.CHERRY_PLANKS);
        wall("bamboo", () -> Blocks.BAMBOO_PLANKS);
        step("stone", () -> Blocks.STONE);
        step("deepslate", () -> Blocks.DEEPSLATE);
        step("blackstone", () -> Blocks.BLACKSTONE);
        step("andesite", () -> Blocks.ANDESITE);
        step("diorite", () -> Blocks.DIORITE);
        step("granite", () -> Blocks.GRANITE);
        step("sandstone", () -> Blocks.SANDSTONE);
        step("red_sandstone", () -> Blocks.RED_SANDSTONE);
        step("prismarine", () -> Blocks.PRISMARINE);
        step("calcite", () -> Blocks.CALCITE);
        step("tuff", () -> Blocks.TUFF);
        step("dripstone", () -> Blocks.DRIPSTONE_BLOCK);
        step("basalt", () -> Blocks.BASALT);
        PLAYMAT = block("playmat", () -> new PlaymatBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.2f).sound(SoundType.WOOL).noOcclusion()), b -> new PlaymatItem(b, new Item.Properties()));
        PLAYMAT_ITEM = ALL_ITEMS.get(ALL_ITEMS.size() - 1);
        for (String set : new String[]{"overworld", "nether", "end"})           // set playmats: fixed art, not dyeable (tools/make_set_playmats.py)
            block(set + "_playmat", () -> new PlaymatBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(0.2f).sound(SoundType.WOOL).noOcclusion(), false));
        FANCY_PLAYMAT = block("fancy_playmat", () -> new PlaymatBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLUE).strength(0.2f).sound(SoundType.WOOL).noOcclusion(), false));
    }

    /** One block entity type serves every display block; the block says where its cards go. */
    public static final RegistryObject<BlockEntityType<CardDisplayBlockEntity>> DISPLAY_BE = BLOCK_ENTITIES.register("card_display",
            () -> BlockEntityType.Builder.of(CardDisplayBlockEntity::new, ALL_BLOCKS.stream().map(o -> (Block) o.get()).toArray(Block[]::new)).build(null));

    private DisplayItems() {}

    private static RegistryObject<Block> block(String name, Supplier<Block> factory) {
        return block(name, factory, b -> new BlockItem(b, new Item.Properties()));
    }

    private static RegistryObject<Block> block(String name, Supplier<Block> factory, Function<Block, Item> item) {
        RegistryObject<Block> b = BLOCKS.register(name, factory);
        ALL_BLOCKS.add(b);
        ALL_ITEMS.add(ITEMS.register(name, () -> item.apply(b.get())));
        return b;
    }



    private static void wall(String wood, Supplier<Block> material) { copyOf(wood + "_card_display", material, WallDisplayBlock::new); }

    private static void step(String stone, Supplier<Block> material) { copyOf(stone + "_card_stand", material, StepStandBlock::new); }

    /** A display block with the strength and sound of the vanilla block it is made from. */
    private static void copyOf(String name, Supplier<Block> material, Function<BlockBehaviour.Properties, Block> factory) {
        block(name, () -> factory.apply(BlockBehaviour.Properties.copy(material.get()).noOcclusion()));
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent e) -> e.enqueueWork(() ->
                net.minecraft.core.cauldron.CauldronInteraction.WATER.put(PLAYMAT_ITEM.get(), com.cardbound.storage.CardDyes.WASH)));
    }
}
