package com.cardbound.display.client;

import com.cardbound.display.CardDisplayBlock;
import com.cardbound.display.CardDisplayBlockEntity;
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
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Draws the cards on every display block with the ordinary item renderer (FIXED context, like an item frame), so card foil, card models
 * and graded slabs look the same as everywhere else and nothing here needs a card mod's classes. Each block says where its cards go and
 * how big they are (see {@link CardDisplayBlock}); this renderer only places them. The placement and the 0.5 size match the Buddycards
 * stand and display renderers.
 */
public class CardDisplayRenderer implements BlockEntityRenderer<CardDisplayBlockEntity> {
    /** Items rendered with FIXED face -Z, so 180 turns the front of the card towards the side {@code front()} names. */
    private static final float CARD_YAW = 180f;

    public CardDisplayRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(CardDisplayBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        Level level = be.getLevel();
        BlockState state = be.getBlockState();
        if (level == null || be.isEmpty() || !(state.getBlock() instanceof CardDisplayBlock block)) return;
        List<Vec3> positions = block.positions(state);
        float yaw = -block.front(state).toYRot(), scale = block.cardScale(), tilt = block.cardTilt();
        Minecraft mc = Minecraft.getInstance();

        for (int i = 0; i < positions.size() && i < CardDisplayBlockEntity.MAX_SLOTS; i++) {
            ItemStack card = be.get(i);
            if (card.isEmpty()) continue;
            Vec3 p = positions.get(i);
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            pose.scale(scale, scale, scale);
            pose.mulPose(Axis.YP.rotationDegrees(yaw));                        // +Z is now the front
            if (block.cardFlat()) {                                           // lies face up, its top towards the far edge
                float spin = block.cardSpin(state, i);
                if (spin != 0f) pose.mulPose(Axis.YP.rotationDegrees(spin));
                pose.mulPose(Axis.XP.rotationDegrees(-90f));
            } else if (tilt != 0f) pose.mulPose(Axis.XP.rotationDegrees(-tilt));   // leans back
            pose.mulPose(Axis.YP.rotationDegrees(CARD_YAW));
            mc.getItemRenderer().renderStatic(card, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buf, level, (int) be.getBlockPos().asLong() + i);
            pose.popPose();
        }
    }
}
