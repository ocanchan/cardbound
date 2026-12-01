package com.cardbound.showdown.client;

import com.cardbound.showdown.core.Matchup;
import com.cardbound.showdown.core.ShowdownType;
import com.cardbound.showdown.net.CardView;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/** Small drawing helpers shared by the Showdown screens. Client only. Everything here is display: the server decides every result. */
public final class ShowdownGfx {
    private ShowdownGfx() {}

    static int argb(int rgb) { return 0xFF000000 | rgb; }

    /**
     * Draws the type on a card (never its strength). Call with the pose positioned on the card's centre and scaled so the card is 8x12 item units
     * (the same pose the card item is drawn in).
     */
    static void badge(GuiGraphics gg, Font font, CardView c) {
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(0, 0, 151f);                      // just in front of the flat card item (drawn at z 150)
        pose.scale(0.25f, 0.25f, 1f);                    // work on the 32 x 48 grid: x -16..16, y -24..24
        int col = argb(c.type().color());
        gg.fill(-16, 14, 16, 24, 0xE0000000);            // type bar along the bottom
        gg.fill(-16, 14, 16, 15, col);
        TypeIcons.icon(gg, c.type(), -4, 15, 9);          // the type icon instead of the type's name
        pose.popPose();
    }

    /** The type chain as a row of icons with arrows: Machine > Beast > Mythic > Warrior > Phantom > Arcana > (Machine). Centred on x. */
    public static void legend(GuiGraphics gg, Font font, int centerX, int y) {
        ShowdownType[] cycle = ShowdownType.cycle();
        int icon = 14, gap = 10;
        int total = (cycle.length + 1) * icon + cycle.length * gap;
        int x = centerX - total / 2;
        for (int i = 0; i <= cycle.length; i++) {
            TypeIcons.icon(gg, cycle[i % cycle.length], x, y, icon);
            if (i < cycle.length) TypeIcons.arrow(gg, x + icon + gap / 2f, y + icon / 2f, 9, 0f);
            x += icon + gap;
        }
        gg.drawCenteredString(font, Component.literal("An arrow means advantage: x2. Disadvantage: x0.5. Anything else, and Neutral: x1.")
                .withStyle(s -> s.withColor(0x999999)), centerX, y + 17, 0xFFFFFF);
    }

    /** Tooltip lines about a card's Showdown profile. */
    public static List<Component> tooltip(CardView c) {
        List<Component> out = new ArrayList<>();
        ShowdownType t = c.type();
        out.add(Component.literal("Showdown: " + t.displayName()).withStyle(s -> s.withColor(t.color())));
        if (t.beats() != null) {
            out.add(Component.literal("Strong against " + t.beats().displayName() + " (x2)").withStyle(s -> s.withColor(0x55FF55)));
            out.add(Component.literal("Weak against " + t.losesTo().displayName() + " (x0.5)").withStyle(s -> s.withColor(0xFF7777)));
        } else {
            out.add(Component.literal("Neutral: x1 against every type").withStyle(s -> s.withColor(0xAAAAAA)));
        }
        return out;
    }

    static String matchupLabel(Matchup m) {
        return switch (m) { case ADVANTAGE -> "Advantage x2"; case NEUTRAL -> "Neutral x1"; case DISADVANTAGE -> "Disadvantage x0.5"; };
    }

    static int matchupColor(Matchup m) {
        return switch (m) { case ADVANTAGE -> 0x55FF55; case NEUTRAL -> 0xFFFFFF; case DISADVANTAGE -> 0xFF7777; };
    }
}
