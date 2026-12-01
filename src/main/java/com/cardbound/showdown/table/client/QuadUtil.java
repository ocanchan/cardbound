package com.cardbound.showdown.table.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Textured quads and boxes for card backs, slots, card edges and holograms. Entity render types only. */
public final class QuadUtil {
    private QuadUtil() {}

    /** Square quad lying flat (facing up), centered. */
    public static void flat(PoseStack pose, VertexConsumer vc, float half, float y, int light, int argb) {
        flatRect(pose, vc, half, half, y, light, argb);
    }

    /** Rectangle lying flat (facing up): halfW along x, halfD along z (z is the forward axis). */
    public static void flatRect(PoseStack pose, VertexConsumer vc, float halfW, float halfD, float y, int light, int argb) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        v(vc, m, n, -halfW, y, halfD, 0, 1, light, argb, 0, 1, 0);
        v(vc, m, n, halfW, y, halfD, 1, 1, light, argb, 0, 1, 0);
        v(vc, m, n, halfW, y, -halfD, 1, 0, light, argb, 0, 1, 0);
        v(vc, m, n, -halfW, y, -halfD, 0, 0, light, argb, 0, 1, 0);
    }

    /** Quad standing in local x/y, centered, facing +z. */
    public static void upright(PoseStack pose, VertexConsumer vc, float halfW, float halfH, int light, int argb) {
        uprightUv(pose, vc, halfW, halfH, light, argb, 0f, 0f, 1f, 1f);
    }

    /** Same, sampling the texture region (u0, vTop) .. (u1, vBottom). */
    public static void uprightUv(PoseStack pose, VertexConsumer vc, float halfW, float halfH, int light, int argb,
                                 float u0, float vTop, float u1, float vBottom) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        v(vc, m, n, -halfW, -halfH, 0, u0, vBottom, light, argb, 0, 0, 1);
        v(vc, m, n, halfW, -halfH, 0, u1, vBottom, light, argb, 0, 0, 1);
        v(vc, m, n, halfW, halfH, 0, u1, vTop, light, argb, 0, 0, 1);
        v(vc, m, n, -halfW, halfH, 0, u0, vTop, light, argb, 0, 0, 1);
    }

    /** A thin slab (the body of a card): top face plus four sides, y from y0 to y1. Use a solid-colour texture. */
    public static void box(PoseStack pose, VertexConsumer vc, float hw, float hd, float y0, float y1, int light, int argb) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        // top
        v(vc, m, n, -hw, y1, hd, 0, 1, light, argb, 0, 1, 0);
        v(vc, m, n, hw, y1, hd, 1, 1, light, argb, 0, 1, 0);
        v(vc, m, n, hw, y1, -hd, 1, 0, light, argb, 0, 1, 0);
        v(vc, m, n, -hw, y1, -hd, 0, 0, light, argb, 0, 1, 0);
        // sides
        v(vc, m, n, -hw, y0, hd, 0, 1, light, argb, 0, 0, 1);
        v(vc, m, n, hw, y0, hd, 1, 1, light, argb, 0, 0, 1);
        v(vc, m, n, hw, y1, hd, 1, 0, light, argb, 0, 0, 1);
        v(vc, m, n, -hw, y1, hd, 0, 0, light, argb, 0, 0, 1);

        v(vc, m, n, hw, y0, -hd, 0, 1, light, argb, 0, 0, -1);
        v(vc, m, n, -hw, y0, -hd, 1, 1, light, argb, 0, 0, -1);
        v(vc, m, n, -hw, y1, -hd, 1, 0, light, argb, 0, 0, -1);
        v(vc, m, n, hw, y1, -hd, 0, 0, light, argb, 0, 0, -1);

        v(vc, m, n, hw, y0, hd, 0, 1, light, argb, 1, 0, 0);
        v(vc, m, n, hw, y0, -hd, 1, 1, light, argb, 1, 0, 0);
        v(vc, m, n, hw, y1, -hd, 1, 0, light, argb, 1, 0, 0);
        v(vc, m, n, hw, y1, hd, 0, 0, light, argb, 1, 0, 0);

        v(vc, m, n, -hw, y0, -hd, 0, 1, light, argb, -1, 0, 0);
        v(vc, m, n, -hw, y0, hd, 1, 1, light, argb, -1, 0, 0);
        v(vc, m, n, -hw, y1, hd, 1, 0, light, argb, -1, 0, 0);
        v(vc, m, n, -hw, y1, -hd, 0, 0, light, argb, -1, 0, 0);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z,
                          float u, float vv, int light, int argb, float nx, float ny, float nz) {
        vc.vertex(m, x, y, z)
                .color((argb >> 16) & 255, (argb >> 8) & 255, argb & 255, (argb >>> 24) & 255)
                .uv(u, vv)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(n, nx, ny, nz)
                .endVertex();
    }
}
