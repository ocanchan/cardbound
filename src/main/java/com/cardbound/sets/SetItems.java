package com.cardbound.sets;

import com.cardbound.Cardbound;
import com.cardbound.storage.BinderItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;

/** Registers the framework's own card sets: every card of {@link SetCards}, every location card of {@link SetLocations}, and one booster pack, one placeable booster box and one set binder per set. */
public final class SetItems {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Cardbound.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Cardbound.MOD_ID);

    /** Set key to its booster pack ({@code cardbound:<set>_booster}). */
    public static final Map<String, RegistryObject<Item>> PACKS = new LinkedHashMap<>();
    /** Card id to its item ({@code cardbound:<id>}). */
    public static final Map<String, RegistryObject<Item>> CARDS = new LinkedHashMap<>();

    /** Location card id to its item ({@code cardbound:<id>}); 5 per set. */
    public static final Map<String, RegistryObject<Item>> LOCATIONS = new LinkedHashMap<>();

    /** Set key to its booster box block ({@code cardbound:<set>_booster_box}) and its item. */
    public static final Map<String, RegistryObject<Block>> BOX_BLOCKS = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<Item>> BOXES = new LinkedHashMap<>();
    /** Set key to its set binder ({@code cardbound:<set>_binder}): holds only cards of that set. */
    public static final Map<String, RegistryObject<Item>> BINDERS = new LinkedHashMap<>();
    /** Binder cover colour (default dye) per set, matching the booster pack. */
    private static final Map<String, Integer> BINDER_COLORS = Map.of("overworld", 0x2F8F32, "nether", 0x9A221C, "end", 0x6A32A8);

    static {
        for (String set : SetCards.SETS) {
            BOX_BLOCKS.put(set, BLOCKS.register(set + "_booster_box", () -> new BoosterBoxBlock(set,
                    BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.0f).sound(SoundType.WOOL))));
            BOXES.put(set, ITEMS.register(set + "_booster_box", () -> new BlockItem(BOX_BLOCKS.get(set).get(), new Item.Properties())));
            BINDERS.put(set, ITEMS.register(set + "_binder", () -> new BinderItem(new Item.Properties().stacksTo(1), set, BINDER_COLORS.get(set), BinderItem.pagesForCards(SetCards.of(set).size()))));
        }
        for (String set : SetCards.SETS) PACKS.put(set, ITEMS.register(set + "_booster", () -> new BoosterPackItem(set)));
        for (SetCards.Def d : SetCards.ALL) CARDS.put(d.id(), ITEMS.register(d.id(), () -> new SetCardItem(d)));
        for (SetLocations.LocDef d : SetLocations.ALL) LOCATIONS.put(d.id(), ITEMS.register(d.id(), () -> new LocationCardItem(d)));
    }

    private SetItems() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }
}
