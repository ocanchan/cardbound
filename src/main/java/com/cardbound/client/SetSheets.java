package com.cardbound.client;

import com.cardbound.Cardbound;
import com.cardbound.carddef.CardCarriers;
import com.cardbound.sets.DataBoosterItem;
import com.cardbound.sets.SetBoosterBoxBlockEntity;
import com.cardbound.sets.SetBoosterBoxItem;
import com.cardbound.storage.DataBinderItem;
import com.cardbound.storage.DeckBoxItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Per-set texture sheets for the data-defined box, booster and binder, and for set deck boxes. A sheet is picked by file name from any namespace:
 * {@code textures/block/booster_box/<set>.png}, {@code textures/item/pack_sheet/<set>.png}, {@code textures/item/binder_sheet/<set>.png}, {@code textures/item/deck_box_sheet/<set>.png}.
 * No such file: the default sheet. The models stay the same; only the UVs are moved from the default sprite to the set's sprite.
 */
@Mod.EventBusSubscriber(modid = Cardbound.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SetSheets {
    private static final String BOX = "block/booster_box", PACK = "item/pack_sheet", BINDER = "item/binder_sheet", DECK = "item/deck_box_sheet";

    /** folder to (set key to sprite id). Replaced as a whole on every resource reload, then only read (chunk threads read it too). */
    private static volatile Map<String, Map<String, ResourceLocation>> sheets = Map.of();

    private SetSheets() {}

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult e) {
        Map<String, Map<String, ResourceLocation>> found = new HashMap<>();
        for (String folder : new String[]{BOX, PACK, BINDER, DECK}) found.put(folder, scan(folder));
        sheets = found;
        Map<ResourceLocation, BakedModel> models = e.getModels();
        item(models, "booster", PACK, "generic", s -> tag(s, DataBoosterItem.SET_TAG));
        item(models, "set_binder", BINDER, "default", s -> tag(s, DataBinderItem.SET_TAG));
        item(models, "deck_box", DECK, "default", s -> tag(s, DeckBoxItem.SET_TAG));
        item(models, "set_booster_box", BOX, "default", SetBoosterBoxItem::setOf);
        for (BlockState state : CardCarriers.SET_BOX_BLOCK.get().getStateDefinition().getPossibleStates()) {
            ModelResourceLocation key = BlockModelShaper.stateToModelLocation(state);
            BakedModel m = models.get(key);
            if (m != null) models.put(key, new Box(m));
        }
    }

    /** The pack sheet PNG of a set as a texture path ({@code ns:textures/item/pack_sheet/<set>.png}); the generic sheet if the set has none. Client only. */
    public static ResourceLocation packTexture(String set) {
        ResourceLocation id = sheets.getOrDefault(PACK, Map.of()).get(set == null ? "" : set);
        if (id == null) id = new ResourceLocation(Cardbound.MOD_ID, PACK + "/generic");
        return new ResourceLocation(id.getNamespace(), "textures/" + id.getPath() + ".png");
    }

    /** The open binder's cover with this binder's sheet (BinderScreen draws that model directly, so item overrides do not reach it). */
    public static BakedModel cover(BakedModel model, ItemStack binder) {
        if (!(binder.getItem() instanceof DataBinderItem)) return model;
        return swapped(model, BINDER, "default", tag(binder, DataBinderItem.SET_TAG), undyed(binder));
    }

    private static String tag(ItemStack s, String key) { return s.getTag() == null ? "" : s.getTag().getString(key); }

    /** A binder nobody has dyed, and any set deck box, show a custom sheet exactly as painted. */
    private static boolean undyed(ItemStack s) {
        return s.getItem() instanceof DeckBoxItem || s.getItem() instanceof DataBinderItem b && !b.hasCustomColor(s);
    }

    private static Map<String, ResourceLocation> scan(String folder) {
        List<ResourceLocation> files = new ArrayList<>(Minecraft.getInstance().getResourceManager()
                .listResources("textures/" + folder, rl -> rl.getPath().endsWith(".png")).keySet());
        // the same name in several namespaces: an add-on's file wins over Cardbound's, then alphabetical order
        files.sort((a, b) -> {
            boolean ca = a.getNamespace().equals(Cardbound.MOD_ID), cb = b.getNamespace().equals(Cardbound.MOD_ID);
            return ca != cb ? (ca ? 1 : -1) : a.compareTo(b);
        });
        Map<String, ResourceLocation> out = new HashMap<>();
        String prefix = "textures/" + folder + "/";
        for (ResourceLocation f : files) {
            String name = f.getPath().substring(prefix.length(), f.getPath().length() - 4);
            out.putIfAbsent(name, new ResourceLocation(f.getNamespace(), folder + "/" + name));
        }
        return out;
    }

    private static void item(Map<ResourceLocation, BakedModel> models, String name, String folder, String fallback, Function<ItemStack, String> set) {
        ModelResourceLocation key = new ModelResourceLocation(Cardbound.MOD_ID, name, "inventory");
        BakedModel m = models.get(key);
        if (m != null) models.put(key, new Root(m, folder, fallback, set));
    }

    private static BakedModel swapped(BakedModel model, String folder, String fallback, String set, boolean undye) {
        ResourceLocation to = sheets.getOrDefault(folder, Map.of()).get(set);
        if (set.equals(fallback) || to == null) return model;
        return new Swap(model, new ResourceLocation(Cardbound.MOD_ID, folder + "/" + fallback), to, undye);
    }

    private static List<BakedQuad> remap(List<BakedQuad> quads, ResourceLocation from, ResourceLocation to, boolean undye) {
        TextureAtlasSprite target = Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(to);
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad q : quads) {
            TextureAtlasSprite old = q.getSprite();
            if (!old.contents().name().equals(from)) { out.add(q); continue; }
            int[] v = q.getVertices().clone();
            int stride = v.length / 4;
            for (int i = 0; i < 4; i++) {
                int u = i * stride + 4;                       // vertex format: x, y, z, colour, u, v, ...
                float fu = (Float.intBitsToFloat(v[u]) - old.getU0()) / (old.getU1() - old.getU0());
                float fv = (Float.intBitsToFloat(v[u + 1]) - old.getV0()) / (old.getV1() - old.getV0());
                v[u] = Float.floatToRawIntBits(target.getU0() + fu * (target.getU1() - target.getU0()));
                v[u + 1] = Float.floatToRawIntBits(target.getV0() + fv * (target.getV1() - target.getV0()));
            }
            out.add(new BakedQuad(v, undye ? -1 : q.getTintIndex(), q.getDirection(), target, q.isShade(), q.hasAmbientOcclusion()));
        }
        return out;
    }

    /** The registered item model: picks the sheet from the stack. */
    private static final class Root extends BakedModelWrapper<BakedModel> {
        private final ItemOverrides overrides;

        Root(BakedModel base, String folder, String fallback, Function<ItemStack, String> set) {
            super(base);
            this.overrides = new ItemOverrides() {
                @Override
                public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                    BakedModel resolved = base.getOverrides().resolve(base, stack, level, entity, seed);
                    if (resolved == null) resolved = base;
                    return swapped(resolved, folder, fallback, set.apply(stack), undyed(stack));
                }
            };
        }

        @Override public ItemOverrides getOverrides() { return overrides; }
    }

    /** A model drawn with another sheet. */
    private static final class Swap extends BakedModelWrapper<BakedModel> {
        private final ResourceLocation from, to;
        private final boolean undye;

        Swap(BakedModel base, ResourceLocation from, ResourceLocation to, boolean undye) {
            super(base);
            this.from = from;
            this.to = to;
            this.undye = undye;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource rand) {
            return remap(originalModel.getQuads(state, side, rand), from, to, undye);
        }

        @Override
        public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource rand,
                                                 @NotNull ModelData data, @Nullable RenderType type) {
            return remap(originalModel.getQuads(state, side, rand, data, type), from, to, undye);
        }

        // These two must keep the wrapper: the default delegation would hand the renderer the unwrapped model.
        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            return new Swap(originalModel.applyTransform(context, pose, leftHand), from, to, undye);
        }

        @Override public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) { return List.of(this); }

        @Override public ItemOverrides getOverrides() { return ItemOverrides.EMPTY; }
    }

    /** The placed box: picks the sheet from the block entity's model data. */
    private static final class Box extends BakedModelWrapper<BakedModel> {
        Box(BakedModel base) { super(base); }

        private static @Nullable ResourceLocation sheet(ModelData data) {
            String set = data.get(SetBoosterBoxBlockEntity.SET);
            return set == null || set.equals("default") ? null : sheets.getOrDefault(BOX, Map.of()).get(set);
        }

        private static ResourceLocation fallback() { return new ResourceLocation(Cardbound.MOD_ID, BOX + "/default"); }

        @Override
        public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos, @NotNull BlockState state, @NotNull ModelData data) {
            ModelData inner = originalModel.getModelData(level, pos, state, data);       // the multipart model adds its own data
            String set = data.get(SetBoosterBoxBlockEntity.SET);
            return set == null ? inner : inner.derive().with(SetBoosterBoxBlockEntity.SET, set).build();
        }

        @Override
        public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource rand,
                                                 @NotNull ModelData data, @Nullable RenderType type) {
            List<BakedQuad> quads = originalModel.getQuads(state, side, rand, data, type);
            ResourceLocation to = sheet(data);
            return to == null ? quads : remap(quads, fallback(), to, false);
        }

        @Override
        public TextureAtlasSprite getParticleIcon(@NotNull ModelData data) {
            ResourceLocation to = sheet(data);
            return to == null ? originalModel.getParticleIcon(data)
                    : Minecraft.getInstance().getModelManager().getAtlas(InventoryMenu.BLOCK_ATLAS).getSprite(to);
        }
    }
}
