package com.cardbound.furniture.client;

import com.cardbound.furniture.BinderShelfBlock;
import com.cardbound.furniture.BinderShelfBlockEntity;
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
 * Draws the binders on a shelf with the binder item's own model (so dye and set covers look as they do in the inventory). The item model is the
 * closed 3D binder: x 2.92..13.05 across (spine at the low x), z 6.42..9.62 thick, y 1.45..14.55. It is turned a quarter so the spine faces the open
 * front, and stood in one of four slots (docs/BINDER_FURNITURE.md: slot centres 2.75, 6.25, 9.75, 13.25).
 */
public class BinderShelfRenderer implements BlockEntityRenderer<BinderShelfBlockEntity> {
    private static final float[] SLOT_X = {2.75f, 6.25f, 9.75f, 13.25f};
    private static final float MODEL_X0 = 2.92f, MODEL_Z0 = 8.02f;      // the model point that is put at the slot centre / the shelf front
    private static final float FRONT_Z = 2.5f, DROP_Y = 0.45f;

    public BinderShelfRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(BinderShelfBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || be.isEmpty() || !(state.getBlock() instanceof BinderShelfBlock)) return;
        float blockstateY = (state.getValue(BinderShelfBlock.FACING).toYRot() + 180f) % 360f;     // the blockstate's y rotation: north 0, east 90...
        Minecraft mc = Minecraft.getInstance();
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-blockstateY));
        pose.translate(-0.5, 0, -0.5);                                         // now in the model's own frame (front = north)
        for (int i = 0; i < BinderShelfBlockEntity.SLOTS; i++) {
            ItemStack binder = be.get(i);
            if (binder.isEmpty()) continue;
            pose.pushPose();
            // turning the model by -90 degrees about y sends its x to world z and its z to world -x; put the point (MODEL_X0, MODEL_Z0) at (slot, FRONT_Z)
            pose.translate((SLOT_X[i] + (MODEL_Z0 - 8f)) / 16f, 0.5f - DROP_Y / 16f, (FRONT_Z - MODEL_X0) / 16f + 0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(-90f));
            mc.getItemRenderer().renderStatic(binder, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buf, level, (int) be.getBlockPos().asLong() + i);
            pose.popPose();
        }
        pose.popPose();
    }
}
