package com.cardbound.slab.client;

import com.cardbound.Cardbound;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the slab item in 3D (inventory, hand, ground, item frames): a thin case with a red label and the card behind a clear window.
 * The model is a flat "builtin/entity"; everything is drawn here. Model space is the usual 0..1 item cube, the slab faces +Z.
 */
public class SlabRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation FRONT = new ResourceLocation(Cardbound.MOD_ID, "textures/item/slab_front.png");
    private static final ResourceLocation BACK = new ResourceLocation(Cardbound.MOD_ID, "textures/item/slab_back.png");
    private static final ResourceLocation PX = new ResourceLocation(Cardbound.MOD_ID, "textures/item/slab_px.png");

    /** The slab: 0.70 wide, 0.98 tall, 0.09 thick, centred in the item cube. 200 texture pixels = 1 unit. */
    private static final float PPU = 200f, W = 140 / PPU, H = 196 / PPU, X0 = 0.5f - W / 2, Y0 = 0.5f - H / 2;
    private static final float ZB = 0.455f, ZF = 0.545f;
    /** Depth step between stacked flat layers: big enough that the depth buffer can tell them apart in hand, in frames and on the ground. */
    private static final float LAYER = 0.003f;

    public SlabRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        Canvas3D c = new Canvas3D(pose, buf, light, overlay);
        c.shell();
        SlabDraw.paint(c, stack);
    }

    private static final class Canvas3D implements SlabCanvas {
        private final PoseStack pose;
        private final MultiBufferSource buf;
        private final int light, overlay;
        private int layer;      // rectangles are stacked in the order they are painted, each a little above the last

        Canvas3D(PoseStack pose, MultiBufferSource buf, int light, int overlay) {
            this.pose = pose; this.buf = buf; this.light = light; this.overlay = overlay;
        }

        @Override public Font font() { return Minecraft.getInstance().font; }

        private static float wx(float px) { return X0 + px / PPU; }
        private static float wy(float py) { return Y0 + (SlabDraw.TEX_H - py) / PPU; }

        /** The case: front and back plates (with their clear windows) and four edges. */
        void shell() {
            VertexConsumer front = buf.getBuffer(RenderType.entityCutoutNoCull(FRONT));
            quad(front, X0, Y0, X0 + W, Y0 + H, ZF, 0, 0, 1, 1, 0xFFFFFFFF, 0, 0, 1);
            VertexConsumer back = buf.getBuffer(RenderType.entityCutoutNoCull(BACK));
            quad(back, X0 + W, Y0, X0, Y0 + H, ZB, 0, 0, 1, 1, 0xFFFFFFFF, 0, 0, -1);
            VertexConsumer px = buf.getBuffer(RenderType.entityCutoutNoCull(PX));
            int edge = 0xFF3A404A;
            side(px, X0, Y0, X0, Y0 + H, edge, -1, 0, 0);                       // left
            side(px, X0 + W, Y0 + H, X0 + W, Y0, edge, 1, 0, 0);                // right
            side(px, X0, Y0 + H, X0 + W, Y0 + H, edge, 0, 1, 0);                // top
            side(px, X0 + W, Y0, X0, Y0, edge, 0, -1, 0);                       // bottom
        }

        /** An upright rectangle at depth z, corners given in model space; (u0,v0)-(u1,v1) pick the part of the texture. */
        private void quad(VertexConsumer vc, float xa, float ya, float xb, float yb, float z, float u0, float v0, float u1, float v1,
                          int argb, float nx, float ny, float nz) {
            v(vc, xa, ya, z, u0, v1, argb, nx, ny, nz);
            v(vc, xb, ya, z, u1, v1, argb, nx, ny, nz);
            v(vc, xb, yb, z, u1, v0, argb, nx, ny, nz);
            v(vc, xa, yb, z, u0, v0, argb, nx, ny, nz);
        }

        /** An edge strip between the front and back plates, from (xa, ya) to (xb, yb). */
        private void side(VertexConsumer vc, float xa, float ya, float xb, float yb, int argb, float nx, float ny, float nz) {
            v(vc, xa, ya, ZB, 0, 0, argb, nx, ny, nz);
            v(vc, xb, yb, ZB, 1, 0, argb, nx, ny, nz);
            v(vc, xb, yb, ZF, 1, 1, argb, nx, ny, nz);
            v(vc, xa, ya, ZF, 0, 1, argb, nx, ny, nz);
        }

        private void v(VertexConsumer vc, float x, float y, float z, float u, float vv, int argb, float nx, float ny, float nz) {
            PoseStack.Pose p = pose.last();
            vc.vertex(p.pose(), x, y, z)
                    .color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24)
                    .uv(u, vv).overlayCoords(overlay).uv2(light).normal(p.normal(), nx, ny, nz).endVertex();
        }

        @Override
        public void rect(float x0, float y0, float x1, float y1, int argb) {
            VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(PX));
            quad(vc, wx(x0), wy(y1), wx(x1), wy(y0), ZF + LAYER * ++layer, 0, 0, 1, 1, argb, 0, 0, 1);   // the grade box and the pips used to share one depth and flickered (z-fighting)
        }

        @Override
        public void text(String s, float x, float y, float scale, int rgb) {
            pose.pushPose();
            pose.translate(wx(x), wy(y), ZF + LAYER * 12);
            float k = scale / PPU;
            pose.scale(k, -k, k);                                               // font space is y-down
            font().drawInBatch(s, 0, 0, 0xFF000000 | rgb, false, pose.last().pose(), buf, Font.DisplayMode.NORMAL, 0, light);
            pose.popPose();
        }

        @Override
        public void badge(ItemStack item, float cx, float cy, float scale) { drawItem(item, cx, cy, scale, ZF + LAYER * 10); }

        @Override
        public void card(ItemStack card, float cx, float cy, float scale) { drawItem(card, cx, cy, scale, (ZB + ZF) / 2); }

        private void drawItem(ItemStack card, float cx, float cy, float scale, float z) {
            try {
                pose.pushPose();
                pose.translate(wx(cx), wy(cy), z);
                float s = 16 * scale / PPU;                                     // the item cell is 16 item pixels wide
                pose.scale(s, s, s);
                Minecraft mc = Minecraft.getInstance();
                mc.getItemRenderer().renderStatic(card, ItemDisplayContext.GUI, light, overlay, pose, buf, mc.level, 0);
            } catch (RuntimeException ex) {
                // a card that cannot be drawn leaves the window empty; the label still tells what it is
            } finally {
                pose.popPose();
            }
        }
    }
}
