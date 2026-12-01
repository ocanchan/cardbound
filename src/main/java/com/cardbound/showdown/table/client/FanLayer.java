package com.cardbound.showdown.table.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Third-person fan: card backs in the right hand of both players while a lineup is being chosen. Follows the arm animation. */
public class FanLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public FanLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buf, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partial, float age, float headYaw, float headPitch) {
        if (!TableClient.bound || TableClient.phase != TableClient.Phase.SELECT) return;
        int n = cardCount(player);
        if (n <= 0) return;
        boolean me = player == Minecraft.getInstance().player;      // only my own cards are known to me: the other fan stays plain
        pose.pushPose();
        getParentModel().rightArm.translateAndRotate(pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90));       // the hand anchor vanilla uses for held items
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(-1f / 16f, 0.125f, -0.625f);
        for (int i = 0; i < n; i++) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(TableHud.angle(i, n)));
            pose.translate(0f, 0.12f, i * 0.002f);
            QuadUtil.upright(pose, buf.getBuffer(RenderType.entityCutoutNoCull(me ? TableBacks.unplaced(i) : TableBacks.generic())), 0.06f, 0.09f, light, 0xFFFFFFFF);
            pose.popPose();
        }
        pose.popPose();
    }

    private static int cardCount(AbstractClientPlayer p) {
        if (p == Minecraft.getInstance().player) return TableClient.locked ? 0 : TableClient.unplacedCount();
        if (p.getGameProfile().getName().equals(TableClient.opponent)) return Math.max(0, TableClient.hand.size() - (TableClient.oppLocked ? 2 : 0));
        return 0;
    }
}
