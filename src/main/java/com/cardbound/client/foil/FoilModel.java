package com.cardbound.client.foil;

import com.cardbound.card.CardMeta;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** A card's inventory model that picks base or base + foil overlay for each stack. Drawn on top, in order, like a multi-layer item. */
final class FoilModel extends BakedModelWrapper<BakedModel> {
    private final BakedModel[] variants = new BakedModel[4];     // [0] = the base model, [1..3] = base + foil_1..3
    private final BakedModel[] overlays;
    private final ItemOverrides overrides;

    FoilModel(BakedModel base, BakedModel[] overlays) {
        super(base);
        this.overlays = overlays;
        variants[0] = base;
        for (int i = 0; i < 3; i++) variants[i + 1] = new Layered(base, overlays[i]);
        this.overrides = new ItemOverrides() {
            @Nullable
            @Override
            public BakedModel resolve(BakedModel model, ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed) {
                BakedModel resolved = base.getOverrides().resolve(base, stack, level, entity, seed);   // the card's own overrides first
                if (resolved == null) resolved = base;
                int foil = CardMeta.foil(stack);
                if (foil <= 0) return resolved;
                return resolved == base ? variants[foil] : new Layered(resolved, overlays[foil - 1]);
            }
        };
    }

    @Override
    public ItemOverrides getOverrides() { return overrides; }

    /** The base model with one overlay model's quads added after its own. */
    private static final class Layered extends BakedModelWrapper<BakedModel> {
        private final BakedModel overlay;

        Layered(BakedModel base, BakedModel overlay) {
            super(base);
            this.overlay = overlay;
        }

        /**
         * The item renderer calls THIS three-argument version (the ModelData one is for blocks). BakedModelWrapper forwards it
         * straight to the wrapped model, so without this override the overlay quads were never asked for and no foil was drawn.
         */
        @NotNull
        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource rand) {
            return join(originalModel.getQuads(state, side, rand), overlay.getQuads(state, side, rand));
        }

        @NotNull
        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource rand,
                                        @NotNull ModelData data, @Nullable RenderType renderType) {
            return join(originalModel.getQuads(state, side, rand, data, renderType),
                    overlay.getQuads(state, side, rand, ModelData.EMPTY, renderType));
        }

        /**
         * The item renderer draws every model of getRenderPasses. BakedModelWrapper forwards that to the wrapped model too, which
         * returns the wrapped model itself, so the layered model was replaced by the plain card right before drawing.
         */
        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) { return List.of(this); }

        private static List<BakedQuad> join(List<BakedQuad> a, List<BakedQuad> b) {
            if (b.isEmpty()) return a;
            List<BakedQuad> out = new ArrayList<>(a.size() + b.size());
            out.addAll(a);
            out.addAll(b);
            return out;
        }

        @Override
        public ItemOverrides getOverrides() { return ItemOverrides.EMPTY; }

        /** BakedModelWrapper returns the wrapped model here, which would drop the overlay; keep the pose, return this. */
        @Override
        public BakedModel applyTransform(net.minecraft.world.item.ItemDisplayContext ctx, PoseStack pose, boolean leftHand) {
            originalModel.applyTransform(ctx, pose, leftHand);
            return this;
        }
    }
}
