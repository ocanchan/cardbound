package com.cardbound.furniture.client;

import com.cardbound.furniture.DeckStandBlock;
import com.cardbound.furniture.DeckStandBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws the deck boxes on a deck stand with the deck box item's own model (dye and set designs look as in the inventory). The item model is the
 * closed box: x 4..12, y 0..11, z 5..11, its front (label) toward north. Slots 0 and 1 stand on the low front tier, 2 and 3 on the raised back
 * tier, each box at {@link #SCALE} (small, so two fit side by side with room to spare). Positions are in the model's frame (front = north), like the shelf.
 */
public class DeckStandRenderer implements BlockEntityRenderer<DeckStandBlockEntity> {
    private static final float SCALE = 0.62f;
    private static final float[] SLOT_X = {4f, 12f, 4f, 12f};              // box centres, model pixels
    private static final float[] SLOT_Z = {4.5f, 4.5f, 11.5f, 11.5f};
    private static final float[] SLOT_Y = {2f, 2f, 5.5f, 5.5f};            // tier tops of models/block/deck_stand.json

    public DeckStandRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(DeckStandBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || be.isEmpty() || !(state.getBlock() instanceof DeckStandBlock)) return;
        float blockstateY = (state.getValue(DeckStandBlock.FACING).toYRot() + 180f) % 360f;
        Minecraft mc = Minecraft.getInstance();
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-blockstateY));
        pose.translate(-0.5, 0, -0.5);                                         // now in the model's own frame
        for (int i = 0; i < DeckStandBlockEntity.SLOTS; i++) {
            ItemStack deck = be.get(i);
            if (deck.isEmpty()) continue;
            pose.pushPose();
            // ItemRenderer puts the model's middle (8, 8, 8) at the origin, so lift by half the model height (8 px, scaled) to stand the box (model y 0) on the tier
            pose.translate(SLOT_X[i] / 16f, (SLOT_Y[i] + 8f * SCALE) / 16f, SLOT_Z[i] / 16f);
            pose.scale(SCALE, SCALE, SCALE);
            mc.getItemRenderer().renderStatic(deck, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buf, level, (int) be.getBlockPos().asLong() + i);
            pose.popPose();
        }
        pose.popPose();
    }
}
