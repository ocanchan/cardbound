package com.cardbound.showdown.table.client;

import com.cardbound.showdown.client.ShowdownGfx;
import com.cardbound.showdown.client.TypeIcons;
import com.cardbound.showdown.core.ShowdownType;
import com.cardbound.showdown.net.CardView;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.overlay.ForgeGui;

import java.util.List;

/** What the world view cannot show: round, VP and timer, the hand as a fan of cards, and the details of the card you look at. */
public final class TableHud {
    private TableHud() {}

    public static void render(ForgeGui gui, GuiGraphics g, float partial, int w, int h) {
        if (!TableClient.active()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui) return;
        Font font = mc.font;
        float time = TableAnim.age + partial;

        // top-left: round, score, timer, then what to do
        StringBuilder top = new StringBuilder("Round " + TableClient.round + "/" + TableClient.rounds);
        top.append("   You ").append(TableAnim.vpShown(true, time)).append(" VP - ").append(TableAnim.vpShown(false, time))
                .append(" VP ").append(TableClient.opponent);
        if (TableClient.phase == TableClient.Phase.SELECT && !TableClient.locked) top.append("   ").append(TableClient.secondsLeft()).append("s");
        g.drawString(font, top.toString(), 8, 8, 0xFFFFFF);
        String hint;
        int hintColor = 0xCCCCCC;
        if (TableClient.finished) hint = "";
        else if (TableClient.phase == TableClient.Phase.RESULT) hint = "Resolving the round...";
        else if (TableClient.locked) {
            hint = TableClient.oppLocked ? "Both lineups are locked." : "Locked in. Waiting for " + TableClient.opponent + "...";
        } else if (TableClient.lineupReady()) {
            hint = TableInput.LOCK.getTranslatedKeyMessage().getString() + ": lock in your lineup";
            hintColor = 0xFFD166;
        } else {
            hint = "Scroll: card   Right-click a slot: place face down   Left-click: take back"
                    + (TableClient.oppLocked ? "   (" + TableClient.opponent + " is ready)" : "");
        }
        if (!hint.isEmpty()) g.drawString(font, hint, 8, 20, hintColor);

        if (TableClient.phase == TableClient.Phase.SELECT) fan(g, font, w, h);
        TypeIcons.cycleLegend(g, font, 56, h - 76, 36, 22);          // bottom left, clear of the fan

        // right: the card you look at, else the card you hold
        CardView c = lookedAt();
        if (c != null) panel(g, font, c, w - 196, 8);
    }

    /** The card under the crosshair (yours on the table, or any face-up card during the reveal), else the selected hand card. */
    private static CardView lookedAt() {
        int hv = TableClient.hover;
        if (TableClient.phase == TableClient.Phase.SELECT && !TableClient.finished) {
            if ((hv == 0 || hv == 1) && TableClient.placed[hv] >= 0 && TableClient.placed[hv] < TableClient.hand.size()) {
                return TableClient.hand.get(TableClient.placed[hv]);
            }
            if (TableClient.canSelect() && TableClient.selected >= 0 && TableClient.selected < TableClient.hand.size()) {
                return TableClient.hand.get(TableClient.selected);
            }
            return null;
        }
        var res = TableAnim.result();
        if (res == null || hv < 0) return null;
        boolean mine = hv < TableGeometry.HIT_OPP_BASE;
        int n = mine ? hv : hv - TableGeometry.HIT_OPP_BASE;
        if (n < 0 || n > 1 || n >= res.clashes().size() || hv == TableGeometry.HIT_MY_DECK) return null;
        if (TableAnim.t(TableAnim.age) < TableAnim.FLIP_AT + 8) return null;     // not revealed yet
        return mine ? res.clashes().get(n).mine() : res.clashes().get(n).theirs();
    }

    private static void panel(GuiGraphics g, Font font, CardView c, int x, int y) {
        g.drawString(font, c.name(), x, y, 0xFFFFFF);
        TypeIcons.icon(g, c.type(), x - 15, y + 8, 12);                 // the card's type next to its Showdown line
        int yy = y + 12;
        for (Component line : ShowdownGfx.tooltip(c)) {
            g.drawString(font, line, x, yy, 0xFFFFFF);
            yy += 10;
        }
    }

    /**
     * The hand as a fan of bare cards at the bottom of the screen. The selected card is raised and larger; cards already lying on
     * the table are left out. A small type icon above each card shows its type, (its strength is hidden).
     */
    private static void fan(GuiGraphics g, Font font, int w, int h) {
        List<CardView> hand = TableClient.hand;
        int n = TableClient.unplacedCount();
        if (n == 0) return;
        PoseStack pose = g.pose();
        int cx = w / 2, baseY = h + 40, radius = 115;
        for (int pass = 0; pass < 2; pass++) {                          // the selected card last, so it sits on top
            int k = 0;
            for (int i = 0; i < hand.size(); i++) {
                if (TableClient.isPlaced(i)) continue;
                boolean sel = i == TableClient.selected && TableClient.canSelect();
                int pos = k++;
                if ((pass == 1) != sel) continue;
                float a = angle(pos, n) * 0.9f;
                float sc = sel ? 4.2f : 3.2f;
                pose.pushPose();
                pose.translate(cx, baseY, 100 + pos);
                pose.mulPose(Axis.ZP.rotationDegrees(a));
                pose.translate(0, -radius - (sel ? 22 : 0), 0);
                pose.scale(sc, sc, 1f);
                g.renderItem(hand.get(i).stack(), -8, -8);
                pose.scale(1f / sc, 1f / sc, 1f);                          // back to pixels for the badge
                ShowdownType t = hand.get(i).type();
                badge(g, t, 0, (int) (-10 * sc) - 4, sel ? 26 : 20);
                pose.popPose();
            }
        }
    }

    /** Degrees of card i of n in the fan, negative = left. */
    static float angle(int i, int n) {
        if (n <= 1) return 0f;
        float total = Math.min(9f * (n - 1), 64f);
        return -total / 2f + total * i / (n - 1);
    }

    /** The type icon centred on (cx, cy), size px across. */
    private static void badge(GuiGraphics g, ShowdownType type, int cx, int cy, int size) {
        TypeIcons.icon(g, type, cx - size / 2, cy - size / 2, size);
    }

    private static void disc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.round(Math.sqrt((double) r * r - (double) dy * dy));
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }
}
