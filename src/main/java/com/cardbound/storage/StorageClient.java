package com.cardbound.storage;

import com.cardbound.Cardbound;
import net.minecraft.client.color.item.ItemColor;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Client side of the deck box and binder: screens, dye tint, the closed-box model. */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class StorageClient {
    /** Item color handler for dyeable card storage: layer 0 (the cover) is dyed, layer 1 (the trim) stays white. Addons use it for their set binders. */
    public static final ItemColor TINT = (stack, layer) -> layer > 0 ? -1 : ((CardDyeable) stack.getItem()).getColor(stack);

    /** Item names (path in the cardbound namespace) that have an open-book cover model {@code item/binder3d/cover_<name>} (tools/make_binder_3d.py). Any other binder opens with the plain one. */
    public static final List<String> BINDER_ITEMS = List.of("binder", "blank_binder", "overworld_binder", "nether_binder", "end_binder");

    /** Add-on binders that ship their own open-book cover: item id to the model {@code <namespace>:item/binder3d/cover_<path>}. See {@link #addCover}. */
    private static final Set<ResourceLocation> ADDON_COVERS = new HashSet<>();

    /**
     * An add-on binder's own front cover in the open book. Call it once (client setup) with the binder's item id, and register the model
     * {@code <namespace>:item/binder3d/cover_<path>} in your own {@code ModelEvent.RegisterAdditional} handler (docs/ADDON_GUIDE.md). Without it the binder opens with the plain cover.
     */
    public static void addCover(ResourceLocation itemId) { ADDON_COVERS.add(itemId); }

    /** The cover model for a binder item, as {@code namespace:name} ({@code cover_<name>} under item/binder3d/), or null for the plain cover. */
    static String coverFor(ResourceLocation id) {
        if (id == null) return null;
        if (ADDON_COVERS.contains(id)) return id.getNamespace() + ":cover_" + id.getPath();
        return Cardbound.MOD_ID.equals(id.getNamespace()) && BINDER_ITEMS.contains(id.getPath()) ? "cover_" + id.getPath() : null;
    }

    /** Deck box: tint 0 is the plastic (dyed; never fully black so the faces stay readable), tint 1 the lettering (black, or white on dark colours). */
    public static final ItemColor DECK_TINT = (stack, layer) -> {
        if (layer < 0) return -1;
        int c = ((CardDyeable) stack.getItem()).getColor(stack);
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        if (layer == 1) return r * 299 + g * 587 + b * 114 < 76500 ? 0xF2F2F2 : 0x111111;
        return Math.max(r, 36) << 16 | Math.max(g, 36) << 8 | Math.max(b, 36);
    };

    private StorageClient() {}

    /** The open binder is drawn from the item's own models: boards, the page leaf and one cover per set. They are not item models, so register them to be baked. */
    @SubscribeEvent
    public static void models(ModelEvent.RegisterAdditional e) {
        for (String n : new String[]{"board_left", "board_right", "leaf"}) e.register(new ResourceLocation(Cardbound.MOD_ID, "item/binder3d/" + n));
        for (String n : BINDER_ITEMS) e.register(new ResourceLocation(Cardbound.MOD_ID, "item/binder3d/cover_" + n));
    }

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Item e) {
        e.register(DECK_TINT, CardItems.DECK_BOX.get());
        e.register(TINT, CardItems.BINDER.get(), CardItems.BLANK_BINDER.get());
        e.register(TINT, com.cardbound.carddef.CardCarriers.SET_BINDER.get());
        e.register(TINT, com.cardbound.sets.SetItems.BINDERS.values().stream().map(r -> (net.minecraft.world.level.ItemLike) r.get()).toArray(net.minecraft.world.level.ItemLike[]::new));
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            MenuScreens.register(StorageMenus.DECK_BOX.get(), CardStorageScreen::new);
            MenuScreens.register(StorageMenus.BINDER.get(), BinderScreen::new);
            // open only while a deck is being built: some cards inside, but not all 16. A new (empty) and a finished box are closed.
            ItemProperties.register(CardItems.DECK_BOX.get(), new ResourceLocation(Cardbound.MOD_ID, "open"),
                    (stack, level, entity, seed) -> stack.hasTag() && stack.getTag().contains("Items") && stack.getTag().getInt("full") == 0 ? 1f : 0f);
        });
    }
}
