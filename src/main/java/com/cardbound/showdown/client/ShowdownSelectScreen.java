package com.cardbound.showdown.client;

import com.cardbound.client.CardGfx;
import com.cardbound.showdown.core.ShowdownRules;
import com.cardbound.showdown.net.CardView;
import com.cardbound.showdown.net.ModNetwork;
import com.cardbound.showdown.net.LocationView;
import com.cardbound.showdown.net.ShowdownRoundOpenPacket;
import com.cardbound.showdown.net.ShowdownSelectPacket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.List;

/**
 * One battle round: the revealed location is shown, then you choose your hidden cards for Slot 1 and Slot 2 from your hand (5 cards).
 * The hand is dealt into a fan along the bottom; hovering lifts a card, clicking plays it into the next free slot, clicking a played card takes
 * it back. "Lock in" sends hand POSITIONS only; the server checks them and owns every Power, type, location effect and result. After locking,
 * the screen stays up (the choice can't change) until the round result arrives. A new screen opens for every round.
 */
public class ShowdownSelectScreen extends Screen {
    private static final int GOLD = 0xFFD24D;
    private static final float HOVER_SCALE = 1.45f, PLAYED_SCALE = 1.15f, EASE = 0.30f;
    private static final int NEEDED = ShowdownRules.CLASHES_PER_ROUND;

    private final String opponent;
    private final int round, rounds, myVp, theirVp, deckCount;
    private final LocationView location;
    private final List<CardView> hand;
    private final List<Integer> selected = new ArrayList<>();   // hand positions, in round order
    private boolean submitted = false, closedByServer = false, opponentLocked = false;
    private int ticksLeft;
    private Button confirm, cancel;

    // per card pose: x, y, rotation (deg), scale  (prev = last tick, cur = this tick, rendered interpolated)
    private float[][] prev, cur;
    private int age, hover = -1, lastMx, lastMy;

    public ShowdownSelectScreen(ShowdownRoundOpenPacket p) {
        super(Component.literal("Showdown"));
        this.opponent = p.opponent();
        this.round = p.round();
        this.rounds = p.rounds();
        this.myVp = p.myVp();
        this.theirVp = p.theirVp();
        this.deckCount = p.deckCount();
        this.location = p.location();
        this.hand = p.hand();
        this.ticksLeft = p.seconds() * 20;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    // ---------- called from ClientHooks ----------
    void setOpponentLocked(boolean locked) { this.opponentLocked = locked; }

    /** The server ended the duel: close without sending a forfeit. */
    void closeFromServer() {
        closedByServer = true;
        Minecraft.getInstance().setScreen(null);
    }

    // ---------- layout (a card is 8x12 item units) ----------
    private float scale() { return Mth.clamp(height * 0.25f / 12f, 3f, 7f); }
    private float cardW() { return 8f * scale(); }
    private float cardH() { return 12f * scale(); }
    private float playY() { return height * 0.47f; }

    @Override
    protected void init() {
        int by = (int) (playY() + cardH() * PLAYED_SCALE * 0.5f + 24);
        confirm = addRenderableWidget(Button.builder(Component.literal("Lock in"), b -> submit())
                .bounds(width / 2 - 105, by, 100, 20).build());
        cancel = addRenderableWidget(Button.builder(Component.literal("Forfeit"), b -> onClose())
                .bounds(width / 2 + 5, by, 100, 20).build());
        refreshButtons();

        // every card starts below the screen and is dealt into the fan
        prev = new float[hand.size()][4];
        cur = new float[hand.size()][4];
        for (int i = 0; i < hand.size(); i++) {
            cur[i][0] = width / 2f;
            cur[i][1] = height + cardH() * 1.2f;
            cur[i][3] = 0.6f;
            System.arraycopy(cur[i], 0, prev[i], 0, 4);
        }
    }

    private void refreshButtons() {
        confirm.active = !submitted && selected.size() == NEEDED;
        cancel.active = !submitted;
    }

    private void submit() {
        if (submitted || selected.size() != NEEDED) return;
        submitted = true;
        ModNetwork.CHANNEL.sendToServer(new ShowdownSelectPacket(selected.stream().mapToInt(Integer::intValue).toArray()));
        refreshButtons();
        CardGfx.playClick(0.7f);
    }

    @Override
    public void onClose() {
        if (!submitted && !closedByServer) ModNetwork.CHANNEL.sendToServer(new ShowdownSelectPacket(new int[0])); // leave = forfeit
        super.onClose();
    }

    // ---------- poses ----------
    private List<Integer> handList() {
        List<Integer> h = new ArrayList<>();
        for (int i = 0; i < hand.size(); i++) if (!selected.contains(i)) h.add(i);
        return h;
    }

    /** Resting pose of the k-th of n cards in the fan. */
    private void handPose(int k, int n, float[] out) {
        float cw = cardW(), ch = cardH();
        float spacing = n <= 1 ? 0f : Math.min(cw * 1.1f, (width * 0.86f - cw) / (n - 1));
        float mid = (n - 1) / 2f;
        float t = n <= 1 || mid == 0 ? 0f : (k - mid) / mid;           // -1 .. 1 across the fan
        float maxAngle = Math.min(12f, 3f * (n - 1));
        out[0] = width / 2f + (k - mid) * spacing;
        out[1] = height - ch * 0.30f + t * t * ch * 0.18f;             // arc: the ends droop, the middle is highest
        out[2] = t * maxAngle;
        out[3] = 1f;
    }

    private void playPose(int j, float[] out) {
        out[0] = width / 2f + (j - (NEEDED - 1) / 2f) * cardW() * 1.45f;
        out[1] = playY();
        out[2] = 0f;
        out[3] = PLAYED_SCALE;
    }

    private int delayOf(int i) { return i * 2; }

    @Override
    public void tick() {
        age++;
        if (ticksLeft > 0 && !submitted) ticksLeft--;
        List<Integer> h = handList();
        int n = h.size();
        hover = submitted ? -1 : pickHover(h, lastMx, lastMy);
        int hk = hover >= 0 ? h.indexOf(hover) : -1;
        float cw = cardW(), ch = cardH();
        float[] t = new float[4];
        for (int i = 0; i < hand.size(); i++) {
            System.arraycopy(cur[i], 0, prev[i], 0, 4);
            if (age < delayOf(i)) continue;
            int sel = selected.indexOf(i);
            if (sel >= 0) {
                playPose(sel, t);
            } else {
                int k = h.indexOf(i);
                handPose(k, n, t);
                if (i == hover) {                                        // lift, straighten and enlarge
                    t[1] = height - ch * 0.78f;
                    t[2] = 0f;
                    t[3] = HOVER_SCALE;
                } else if (hk >= 0 && Math.abs(k - hk) <= 3) {            // neighbours part to make room
                    t[0] += Math.signum(k - hk) * cw * 0.35f / (1 + Math.abs(k - hk));
                }
            }
            for (int c = 0; c < 4; c++) cur[i][c] += (t[c] - cur[i][c]) * EASE;
        }
    }

    // ---------- hit testing ----------
    private static boolean inRotatedRect(double mx, double my, float x, float y, float rotDeg, float halfW, float halfH) {
        double a = Math.toRadians(rotDeg), cos = Math.cos(a), sin = Math.sin(a);
        double dx = mx - x, dy = my - y;
        double lx = dx * cos + dy * sin, ly = -dx * sin + dy * cos;
        return Math.abs(lx) <= halfW && Math.abs(ly) <= halfH;
    }

    /** Which hand card is under the mouse (hand position, or -1). The card already lifted stays hovered while the mouse is on it. */
    private int pickHover(List<Integer> h, double mx, double my) {
        float cw = cardW(), ch = cardH();
        if (hover >= 0 && h.contains(hover) && cur != null && hover < cur.length) {
            float[] c = cur[hover];
            if (Math.abs(mx - c[0]) <= cw * HOVER_SCALE / 2f && Math.abs(my - c[1]) <= ch * HOVER_SCALE / 2f) return hover;
        }
        int n = h.size();
        float[] p = new float[4];
        for (int k = n - 1; k >= 0; k--) {                               // top-most card first
            handPose(k, n, p);
            if (inRotatedRect(mx, my, p[0], p[1], p[2], cw / 2f, ch / 2f)) return h.get(k);
        }
        return -1;
    }

    private int playedAt(double mx, double my) {
        float[] p = new float[4];
        for (int j = 0; j < selected.size(); j++) {
            playPose(j, p);
            if (inRotatedRect(mx, my, p[0], p[1], 0f, cardW() * PLAYED_SCALE / 2f, cardH() * PLAYED_SCALE / 2f)) return j;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (submitted) return false;                                     // a locked lineup can't change
        int j = playedAt(mx, my);
        if (j >= 0) {                                                    // take it back into the hand
            selected.remove(j);
            refreshButtons();
            CardGfx.playClick(0.8f);
            return true;
        }
        if (button == 0 && selected.size() < NEEDED) {
            int h = pickHover(handList(), mx, my);
            if (h >= 0) {                                                // play it
                selected.add(h);
                hover = -1;
                refreshButtons();
                CardGfx.playClick(1.3f);
                return true;
            }
        }
        return false;
    }

    // ---------- render ----------
    private void drawCard(GuiGraphics gg, int i, float z, float pt) {
        float x = Mth.lerp(pt, prev[i][0], cur[i][0]);
        float y = Mth.lerp(pt, prev[i][1], cur[i][1]);
        float rot = Mth.lerp(pt, prev[i][2], cur[i][2]);
        float sc = Mth.lerp(pt, prev[i][3], cur[i][3]);
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.ZP.rotationDegrees(rot));
        float s = scale() * sc;
        pose.scale(s, s, 1f);
        gg.renderItem(hand.get(i).stack(), -8, -8);
        ShowdownGfx.badge(gg, font, hand.get(i));
        pose.popPose();
    }

    @Override
    public void render(GuiGraphics gg, int mx, int my, float pt) {
        lastMx = mx;
        lastMy = my;
        renderBackground(gg);
        float time = age + pt, cw = cardW(), ch = cardH();
        PoseStack pose = gg.pose();

        gg.drawCenteredString(font, "Round " + round + "/" + rounds + "   You " + myVp + " - " + theirVp + " " + opponent + "   (first to " + ShowdownRules.VP_TO_WIN + " VP)", width / 2, 8, GOLD);
        gg.drawCenteredString(font, submitted
                ? (opponentLocked ? "Locked in. " + opponent + " has locked in too: revealing..." : "Locked in. Waiting for " + opponent + "...")
                : "Pick " + NEEDED + " of your " + hand.size() + " cards for Slot 1 and Slot 2 (" + selected.size() + "/" + NEEDED + "). Click to play, click again to take back."
                + (opponentLocked ? " " + opponent + " has locked in." : ""), width / 2, 20, submitted ? 0x55FF55 : 0xFFFFFF);
        ShowdownGfx.legend(gg, font, width / 2, 33);
        gg.drawCenteredString(font, Component.literal("Location: ").withStyle(st -> st.withColor(0xAAAAAA))
                .append(Component.literal(location.name()).withStyle(st -> st.withColor(GOLD)))
                .append(Component.literal(" - " + location.description() + " (" + location.vpPerClash() + " VP per clash)").withStyle(st -> st.withColor(0xFFFFFF))),
                width / 2, 57, 0xFFFFFF);
        gg.drawString(font, "Deck: " + deckCount, 8, height - 14, 0xAAAAAA);

        int secs = (ticksLeft + 19) / 20;
        if (!submitted) gg.drawString(font, String.format("Time %d:%02d", secs / 60, secs % 60), width - 70, 8, secs <= 10 ? 0xFF5555 : 0xFFFFFF);

        // round slots
        float[] p = new float[4];
        for (int j = 0; j < NEEDED; j++) {
            playPose(j, p);
            int hw = (int) (cw * PLAYED_SCALE / 2f) + 3, hh = (int) (ch * PLAYED_SCALE / 2f) + 3;
            int x = (int) p[0], y = (int) p[1];
            gg.fill(x - hw, y - hh, x + hw, y + hh, 0x55FFFFFF);
            gg.fill(x - hw + 1, y - hh + 1, x + hw - 1, y + hh - 1, 0x99000000);
            gg.drawCenteredString(font, "Slot " + (j + 1), x, y - hh - 11, j < selected.size() ? 0x55FF55 : 0xAAAAAA);
        }

        // hand (left to right, hovered card on top)
        List<Integer> h = handList();
        int hoveredHand = -1;
        for (int k = 0; k < h.size(); k++) {
            int i = h.get(k);
            if (i == hover) { hoveredHand = i; continue; }
            drawCard(gg, i, 10f + k * 2.5f, pt);
        }
        if (hoveredHand >= 0) {
            float hx = Mth.lerp(pt, prev[hoveredHand][0], cur[hoveredHand][0]);
            float hy = Mth.lerp(pt, prev[hoveredHand][1], cur[hoveredHand][1]);
            float hs = Mth.lerp(pt, prev[hoveredHand][3], cur[hoveredHand][3]);
            pose.pushPose();
            pose.translate(0, 0, 300f);
            CardGfx.glow(gg, (int) hx, (int) hy, (int) (cw * hs / 2f), (int) (ch * hs / 2f),
                    ShowdownGfx.argb(hand.get(hoveredHand).type().color()) & 0xFFFFFF, time, 60);
            pose.popPose();
            drawCard(gg, hoveredHand, 170f, pt);
        }

        // played cards, always on top while they fly up
        int hoveredPlayed = submitted ? -1 : playedAt(mx, my);
        for (int j = 0; j < selected.size(); j++) {
            int i = selected.get(j);
            drawCard(gg, i, 200f + j * 5f, pt);
            float x = Mth.lerp(pt, prev[i][0], cur[i][0]);
            float y = Mth.lerp(pt, prev[i][1], cur[i][1]);
            pose.pushPose();
            pose.translate(0, 0, 330f);
            gg.drawCenteredString(font, hand.get(i).name(), (int) x, (int) (y + ch * PLAYED_SCALE * 0.5f + 5f),
                    j == hoveredPlayed ? 0xFF8888 : 0xFFFFFF);
            pose.popPose();
        }

        super.render(gg, mx, my, pt);

        int tipIdx = hoveredPlayed >= 0 ? selected.get(hoveredPlayed) : hoveredHand;
        if (tipIdx >= 0) {
            CardView c = hand.get(tipIdx);
            List<Component> tip = new ArrayList<>(c.stack().getTooltipLines(Minecraft.getInstance().player, TooltipFlag.NORMAL));
            tip.addAll(ShowdownGfx.tooltip(c));
            if (hoveredPlayed >= 0) tip.add(Component.literal("Click to take back"));
            gg.renderComponentTooltip(font, tip, mx, my);
        }
    }
}
