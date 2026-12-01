package com.cardbound.showdown.client;

import com.cardbound.showdown.core.ShowdownType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumMap;
import java.util.Map;

/**
 * The type icons (a round orb with a symbol per type) and the "cycle" diagram: the six types in a ring with an arrow from each
 * type to the one it has advantage over, like an element wheel. Client only; textures are in
 * {@code assets/cardbound/textures/gui/type/<id>.png} (32x32) and {@code textures/gui/arrow.png} (16x16, points right).
 */
public final class TypeIcons {
    private static final Map<ShowdownType, ResourceLocation> TEX = new EnumMap<>(ShowdownType.class);
    private static final ResourceLocation ARROW = new ResourceLocation("cardbound", "textures/gui/arrow.png");

    private TypeIcons() {}

    public static ResourceLocation texture(ShowdownType t) {
        return TEX.computeIfAbsent(t, k -> new ResourceLocation("cardbound", "textures/gui/type/" + k.id() + ".png"));
    }

    /** The icon of a type with its top-left corner at (x, y), size x size pixels. */
    public static void icon(GuiGraphics g, ShowdownType t, int x, int y, int size) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(texture(t), x, y, size, size, 0f, 0f, 32, 32, 32, 32);
    }

    /** The arrow (pointing right) centred on (cx, cy), turned by {@code degrees} clockwise on screen. */
    public static void arrow(GuiGraphics g, float cx, float cy, int size, float degrees) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(degrees));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(ARROW, -size / 2, -size / 2, size, size, 0f, 0f, 16, 16, 16, 16);
        pose.popPose();
    }

    /**
     * The type cycle as a ring, centred on (cx, cy): Machine at the top, then clockwise Beast, Mythic, Warrior, Phantom, Arcana;
     * every arrow points from the type that has advantage to the type it beats. Radius {@code ring}, icon size {@code icon}.
     * About (2 * ring + icon) pixels across.
     */
    public static void cycleRing(GuiGraphics g, int cx, int cy, int ring, int icon) {
        ShowdownType[] c = ShowdownType.cycle();
        int n = c.length;
        int arrowSize = Math.max(8, icon / 2 + 2);
        for (int i = 0; i < n; i++) {                                    // arrows first, the icons overlap their ends
            double mid = Math.toRadians(-90 + 360.0 * (i + 0.5) / n);
            arrow(g, (float) (cx + ring * Math.cos(mid)), (float) (cy + ring * Math.sin(mid)), arrowSize, (float) Math.toDegrees(mid) + 90f);
        }
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(-90 + 360.0 * i / n);
            icon(g, c[i], (int) Math.round(cx + ring * Math.cos(a)) - icon / 2, (int) Math.round(cy + ring * Math.sin(a)) - icon / 2, icon);
        }
    }

    /** The ring with a short explanation under it. Returns the height used. */
    public static int cycleLegend(GuiGraphics g, Font font, int cx, int cy, int ring, int icon) {
        cycleRing(g, cx, cy, ring, icon);
        int y = cy + ring + icon / 2 + 3;
        int x0 = Math.max(4, cx - ring - icon / 2);                      // left aligned with the ring, never off the screen
        g.drawString(font, "Arrow = advantage (x2 Power)", x0, y, 0xFFC8C8C8);
        icon(g, ShowdownType.NEUTRAL, x0, y + 10, 9);
        g.drawString(font, "Neutral: always x1", x0 + 12, y + 10, 0xFFC8C8C8);
        return y + 20 - (cy - ring - icon / 2);
    }
}
