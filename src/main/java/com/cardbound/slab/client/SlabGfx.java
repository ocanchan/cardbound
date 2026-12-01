package com.cardbound.slab.client;

import com.cardbound.Cardbound;
import com.cardbound.slab.Slabs;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Draws a slab flat in a GUI, with a readable label: PUBLIC API for addon screens (pack reveals, binders, shops).
 * {@code SlabGfx.draw(gg, slab, x, y, 96)} draws a 96 pixel tall slab with its top-left corner at (x, y).
 */
public final class SlabGfx {
    private static final ResourceLocation FRONT = new ResourceLocation(Cardbound.MOD_ID, "textures/item/slab_front.png");

    private SlabGfx() {}

    /** Width that goes with a given height (the slab is 140 : 196). */
    public static int widthFor(int height) { return Math.round(height * SlabDraw.TEX_W / (float) SlabDraw.TEX_H); }

    /** Draws {@code slab} (a stack of the slab item; use {@link Slabs#preview} for a card that is not graded yet). Anything else is ignored. */
    public static void draw(GuiGraphics gg, ItemStack slab, int x, int y, int height) {
        if (!Slabs.isSlab(slab)) return;
        float k = height / (float) SlabDraw.TEX_H;
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(k, k, 1f);
        gg.fill(12, 56, 128, 186, 0xFF2A2E36);                       // what shows behind the card in the clear window
        RenderSystem.enableBlend();
        gg.blit(FRONT, 0, 0, SlabDraw.TEX_W, SlabDraw.TEX_H, 0, 0, SlabDraw.TEX_W, SlabDraw.TEX_H, SlabDraw.TEX_W, SlabDraw.TEX_H);
        SlabDraw.paint(new Canvas2D(gg), slab);
        pose.popPose();
    }

    private record Canvas2D(GuiGraphics gg) implements SlabCanvas {
        @Override public Font font() { return Minecraft.getInstance().font; }

        @Override
        public void rect(float x0, float y0, float x1, float y1, int argb) {
            gg.fill(Math.round(x0), Math.round(y0), Math.round(x1), Math.round(y1), argb);
        }

        @Override
        public void text(String s, float x, float y, float scale, int rgb) {
            PoseStack p = gg.pose();
            p.pushPose();
            p.translate(x, y, 0);
            p.scale(scale, scale, 1f);
            gg.drawString(font(), s, 0, 0, 0xFF000000 | rgb, false);
            p.popPose();
        }

        @Override
        public void badge(ItemStack item, float cx, float cy, float scale) { card(item, cx, cy, scale); }

        @Override
        public void card(ItemStack card, float cx, float cy, float scale) {
            PoseStack p = gg.pose();
            p.pushPose();
            p.translate(cx - 8 * scale, cy - 8 * scale, 0);
            p.scale(scale, scale, 1f);
            gg.renderItem(card, 0, 0);
            p.popPose();
        }
    }
}
