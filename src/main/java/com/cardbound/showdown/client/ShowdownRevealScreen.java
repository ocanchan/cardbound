package com.cardbound.showdown.client;

import com.cardbound.client.CardBacks;
import com.cardbound.client.CardGfx;
import com.cardbound.showdown.core.Matchup;
import com.cardbound.showdown.net.CardView;
import com.cardbound.showdown.net.ShowdownRoundResultPacket;
import com.cardbound.showdown.net.ShowdownRoundResultPacket.Clash;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Plays back one battle round the server already decided: two clashes, one after the other (Slot 1, then Slot 2). Each clash: both face-down
 * cards fly in and CLASH in the middle (flash, shockwave, sparks, screen shake), recoil apart, flip to reveal, show type + Power, then the matchup
 * multiplier and the location's change (never the hidden strength or the score); the WINNER slides to the middle with a shine while the loser is dimmed (a tied clash
 * keeps both cards where they are and awards nothing). Afterwards the screen shows the VP totals; after the last round it shows the match result.
 * Click to skip to the next clash. Strength and scores are never shown.
 */
public class ShowdownRevealScreen extends Screen {
    // ticks inside a round
    private static final int ROUND_T = 150;
    private static final int T_FLY = 16;          // cards collide here
    private static final int T_BOUNCE_END = 36;   // recoil finished
    private static final int T_FLIP = 40, T_FLIP_END = 56;
    private static final int T_POWER = 62;        // type + Power
    private static final int T_MULT = 82;         // matchup multiplier and score
    private static final int T_WIN = 108;         // winner moves to the middle and shines
    private static final int T_SLIDE = 22;
    private static final int GOLD = 0xFFD24D;

    private final ShowdownRoundResultPacket result;
    private final CardBacks.Theme[][] themes;      // [round][0 = mine, 1 = theirs]
    private final List<Spark> sparks = new ArrayList<>();
    private final Random rng = new Random();
    private int age, cameraShake, lastRound = -1, lastPhase = -1;
    private boolean finalPlayed;

    public ShowdownRevealScreen(ShowdownRoundResultPacket result) {
        super(Component.literal("Showdown"));
        this.result = result;
        this.themes = new CardBacks.Theme[result.clashes().size()][2];
        for (int i = 0; i < themes.length; i++) {
            themes[i][0] = CardBacks.themeOf(result.clashes().get(i).mine().stack());
            themes[i][1] = CardBacks.themeOf(result.clashes().get(i).theirs().stack());
        }
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
                .bounds(width - 86, height - 26, 78, 20).build());
    }

    @Override
    public boolean isPauseScreen() { return false; }

    // ---------- layout (a card is 8x12 item units) ----------
    private float scale() { return Mth.clamp(height * 0.28f / 12f, 3f, 8f); }
    private float cardW() { return 8f * scale(); }
    private float cardH() { return 12f * scale(); }
    private float cx() { return width / 2f; }
    private float cy() { return height * 0.40f; }
    private float restOffset() { return Math.min(width * 0.3f, cardW() * 1.7f + 14f); }
    private float touchOffset() { return cardW() * 0.46f; }

    private static float easeOutBack(float u) {
        float c1 = 1.70158f, c3 = c1 + 1f, v = u - 1f;
        return 1f + c3 * v * v * v + c1 * v * v;
    }

    private static float easeOut(float u) { float v = 1f - u; return 1f - v * v * v; }

    // ---------- tick ----------
    private static int phaseOf(int t) {
        return t >= T_WIN ? 5 : t >= T_MULT ? 4 : t >= T_POWER ? 3 : t >= T_FLIP ? 2 : t >= T_FLY ? 1 : 0;
    }

    @Override
    public void tick() {
        age++;
        if (cameraShake > 0) cameraShake--;
        int n = result.clashes().size();
        int round = age / ROUND_T, t = age % ROUND_T;
        if (round < n) {
            int phase = phaseOf(t);
            if (round != lastRound || phase != lastPhase) {
                lastRound = round;
                lastPhase = phase;
                onPhase(round, phase);
            }
        } else if (!finalPlayed) {
            finalPlayed = true;
            finalEffects();
        }
        sparks.removeIf(sp -> { sp.update(); return sp.life <= 0; });
    }

    private static void ui(SoundEvent e, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, volume));
    }

    private void burst(float x, float y, int count, float speed, boolean gold) {
        for (int k = 0; k < count; k++) {
            float ang = rng.nextFloat() * Mth.TWO_PI, sp = (0.4f + rng.nextFloat()) * speed;
            int col = gold ? (rng.nextBoolean() ? GOLD : 0xFFFFFF) : (rng.nextBoolean() ? 0xFFFFFF : 0xFFE9A0);
            sparks.add(new Spark(x, y, Mth.cos(ang) * sp, Mth.sin(ang) * sp, col, 2f + rng.nextFloat() * 3f,
                    16 + rng.nextInt(24), rng.nextInt(3) == 0));
        }
    }

    private void onPhase(int round, int phase) {
        Clash r = result.clashes().get(round);
        switch (phase) {
            case 0 -> ui(SoundEvents.PLAYER_ATTACK_SWEEP, 1.4f, 0.6f);                 // cards whoosh in
            case 1 -> {                                                                 // CLASH
                burst(cx(), cy(), 40, 4.5f, false);
                cameraShake = 10;
                ui(SoundEvents.ANVIL_PLACE, 1.6f, 0.5f);
                ui(SoundEvents.PLAYER_ATTACK_CRIT, 1.0f, 0.8f);
            }
            case 2 -> CardGfx.playClick(1.2f);                                          // flip
            case 3 -> CardGfx.playClick(0.8f);                                          // type + Power
            case 4 -> {                                                                 // multiplier: a cue that depends on the matchup
                if (r.myMatchup() == Matchup.ADVANTAGE) ui(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.5f, 0.8f);
                else if (r.myMatchup() == Matchup.DISADVANTAGE) ui(SoundEvents.NOTE_BLOCK_BASS.value(), 0.7f, 0.8f);
                else CardGfx.playClick(1.0f);
                if (r.theirMatchup() == Matchup.ADVANTAGE) ui(SoundEvents.NOTE_BLOCK_BELL.value(), 0.6f, 0.6f);
            }
            default -> {                                                                // winner shines (nothing happens on a draw)
                if (r.result() != 0) {
                    burst(cx(), cy(), 50, 4f, true);
                    cameraShake = Math.max(cameraShake, 6);
                    CardGfx.playReveal((r.result() > 0 ? r.mine() : r.theirs()).stack());
                }
            }
        }
    }

    private void finalEffects() {
        if (!result.matchOver()) { CardGfx.playClick(1.0f); return; }
        if (result.outcome() > 0) {
            burst(cx(), cy(), 90, 5f, true);
            ui(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1f);
            ui(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0f, 1f);
        } else if (result.outcome() < 0) {
            ui(SoundEvents.VILLAGER_NO, 1.0f, 1f);
        } else {
            ui(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.0f, 1f);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        int round = age / ROUND_T;
        if (round < result.clashes().size()) age = (round + 1) * ROUND_T;
        return true;
    }

    // ---------- render ----------
    @Override
    public void render(GuiGraphics gg, int mx, int my, float pt) {
        float time = age + pt;
        int n = result.clashes().size();
        int round = Math.min(age / ROUND_T, n);
        float t = (age % ROUND_T) + pt;
        PoseStack pose = gg.pose();

        pose.pushPose();
        if (cameraShake > 0) {
            float m = cameraShake * 0.4f;
            pose.translate((rng.nextFloat() - 0.5f) * m * 2, (rng.nextFloat() - 0.5f) * m * 2, 0);
        }
        gg.fill(-20, -20, width + 20, height + 20, 0x66000000); // light dim, world stays visible

        int myPts = result.myVpBefore(), theirPts = result.theirVpBefore();
        for (int i = 0; i < n; i++) {
            if (!(i < round || (i == round && (age % ROUND_T) >= T_WIN + 10))) continue;
            myPts += result.clashes().get(i).myVp();
            theirPts += result.clashes().get(i).theirVp();
        }
        String score = "You  " + myPts + " - " + theirPts + " VP  " + result.opponent();
        gg.drawCenteredString(font, "Round " + result.round() + "/" + result.rounds() + "     " + score, width / 2, 8, GOLD);
        gg.drawCenteredString(font, Component.literal(result.location().name()).withStyle(st -> st.withColor(GOLD))
                .append(Component.literal(" - " + result.location().description() + " (" + result.location().vpPerClash() + " VP per clash)").withStyle(st -> st.withColor(0xAAAAAA))), width / 2, 20, 0xFFFFFF);
        if (round < n) gg.drawCenteredString(font, "Slot " + (round + 1), width / 2, 34, 0xFFFFFF);

        if (round >= n) renderFinal(gg, time);
        else renderRound(gg, result.clashes().get(round), round, t, time);

        pose.pushPose();
        pose.translate(0, 0, 200);
        for (Spark sp : sparks) sp.render(gg);
        pose.popPose();
        pose.popPose();

        super.render(gg, mx, my, pt);
    }

    private void renderRound(GuiGraphics gg, Clash r, int round, float t, float time) {
        float cw = cardW(), ch = cardH(), cx = cx(), cy = cy();
        float rest = restOffset(), touch = touchOffset();
        float flipP = Mth.clamp((t - T_FLIP) / (T_FLIP_END - T_FLIP), 0f, 1f);
        boolean front = flipP > 0.5f;
        float sx = Math.max(0.03f, Math.abs(Mth.cos(flipP * (float) Math.PI)));
        float pop = 1f + 0.12f * Mth.sin(flipP * (float) Math.PI);
        float win = Mth.clamp((t - T_WIN) / T_SLIDE, 0f, 1f), winE = easeOut(win);
        boolean resolved = t >= T_WIN;
        int res = r.result();                                 // 1 mine won, -1 theirs won, 0 drawn

        float[] x = new float[2], y = new float[2], rot = new float[2], sc = new float[2], dim = new float[2];
        for (int k = 0; k < 2; k++) {
            int side = k == 0 ? -1 : 1;                      // mine on the left, theirs on the right
            float start = cx + side * (width * 0.5f + cw), touchX = cx + side * touch, restX = cx + side * rest;
            float px, rz = 0f;
            if (t < T_FLY) {                                 // fly in (accelerating) and tilt toward each other
                float p = t / T_FLY;
                px = Mth.lerp(p * p * p, start, touchX);
                rz = -side * 12f * p;
            } else if (t < T_BOUNCE_END) {                   // recoil after the impact
                float u = (t - T_FLY) / (T_BOUNCE_END - T_FLY);
                px = Mth.lerp(easeOutBack(u), touchX, restX);
                rz = -side * 12f * (1f - Mth.clamp(u * 2f, 0f, 1f));
            } else {
                px = restX;
            }
            x[k] = px; y[k] = cy; rot[k] = rz; sc[k] = 1f;
            if (resolved && res != 0) {
                boolean isWinner = (k == 0) == (res > 0);
                if (isWinner) { x[k] = Mth.lerp(winE, restX, cx); y[k] = cy - 10f * winE; sc[k] = 1f + 0.3f * winE; }
                else { x[k] = restX + side * 36f * winE; y[k] = cy + 18f * winE; sc[k] = 1f - 0.18f * winE; dim[k] = winE; }
            }
        }

        // winner: shine to the middle (rays + glow) behind the cards
        if (resolved && res != 0) {
            int w = res > 0 ? 0 : 1;
            float a = Mth.clamp((t - T_WIN) / 12f, 0f, 1f);
            drawRays(gg, x[w], y[w], ch * sc[w] * 1.35f, 16, time, a);
            CardGfx.glow(gg, (int) x[w], (int) y[w], (int) (cw * 0.5f * sc[w]), (int) (ch * 0.5f * sc[w]), GOLD, time, (int) (a * 70));
        }

        CardView[] views = {r.mine(), r.theirs()};
        for (int k = 0; k < 2; k++) {
            boolean isWinner = resolved && res != 0 && (k == 0) == (res > 0);
            float shine = isWinner ? (((t - T_WIN - 6f) % 50f) / 22f) : -1f; // sweeping light, repeats
            drawCard(gg, views[k], themes[round][k], x[k], y[k], rot[k], sc[k] * pop, sx, front, dim[k], shine);
        }

        // impact: shockwave ring + white flash
        if (t >= T_FLY && t < T_FLY + 16) {
            float u = (t - T_FLY) / 16f;
            int rr = (int) ((t - T_FLY) * ch * 0.09f), al = (int) (200 * (1f - u)), th = 3;
            int c = CardGfx.withAlpha(0xFFFFFF, al), ix = (int) cx, iy = (int) cy;
            gg.fill(ix - rr, iy - rr, ix + rr, iy - rr + th, c);
            gg.fill(ix - rr, iy + rr - th, ix + rr, iy + rr, c);
            gg.fill(ix - rr, iy - rr, ix - rr + th, iy + rr, c);
            gg.fill(ix + rr - th, iy - rr, ix + rr, iy + rr, c);
        }
        if (t >= T_FLY && t < T_FLY + 8) {
            gg.fill(-20, -20, width + 20, height + 20, CardGfx.withAlpha(0xFFFFFF, (int) (130 * (1f - (t - T_FLY) / 8f))));
        }

        // names, type + Power, matchup and exact score follow the cards
        for (int k = 0; k < 2; k++) {
            CardView c = views[k];
            Matchup m = k == 0 ? r.myMatchup() : r.theirMatchup();
            int mod = k == 0 ? r.myMod() : r.theirMod();
            float below = ch * 0.5f * sc[k] + 10f;
            int ix = (int) x[k];
            if (front) gg.drawCenteredString(font, c.name(), ix, (int) (y[k] - ch * 0.5f * sc[k] - 12f), CardGfx.rarityColor(c.stack()));
            if (t >= T_POWER)
                gg.drawCenteredString(font, c.type().displayName() + "", ix, (int) (y[k] + below), ShowdownGfx.argb(c.type().color()));
            if (t >= T_MULT) {
                gg.drawCenteredString(font, ShowdownGfx.matchupLabel(m), ix, (int) (y[k] + below + 12f), ShowdownGfx.matchupColor(m));
                if (mod != 0)
                    gg.drawCenteredString(font, (mod > 0 ? "Location +" : "Location -") + Matchup.format(Math.abs(mod)), ix, (int) (y[k] + below + 24f),
                            mod > 0 ? 0x7CE07C : 0xFF6A5A);
            }
        }
        if (resolved) {
            int w = res >= 0 ? 0 : 1;
            int ym = (int) (y[w] + ch * 0.5f * sc[w] + 10f + 24f + 16f);
            String text = res == 0 ? "Tie: no VP" : res > 0 ? "You win this clash! +" + r.myVp() + " VP" : result.opponent() + " wins this clash (+" + r.theirVp() + " VP)";
            gg.drawCenteredString(font, text, width / 2, ym, res == 0 ? 0xFFFFFF : res > 0 ? 0x55FF55 : 0xFF5555);
        }
        gg.drawString(font, "Click to skip", 8, height - 14, 0x777777);
    }

    private void renderFinal(GuiGraphics gg, float time) {
        if (!result.matchOver()) {
            gg.drawCenteredString(font, "Round " + result.round() + " complete", width / 2, (int) cy() - 10, 0xFFFFFF);
            gg.drawCenteredString(font, "You  " + result.myVp() + " - " + result.theirVp() + " VP  " + result.opponent(), width / 2, (int) cy() + 6, GOLD);
            gg.drawCenteredString(font, "The next round starts soon...", width / 2, (int) cy() + 24, 0xAAAAAA);
            return;
        }
        int o = result.outcome();
        if (o > 0) drawRays(gg, cx(), cy(), Math.min(width, height) * 0.5f, 18, time, 1f);
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(cx(), cy(), 0);
        float pulse = 1f + 0.05f * Mth.sin(time * 0.2f);
        pose.scale(4f * pulse, 4f * pulse, 1f);
        gg.drawCenteredString(font, o > 0 ? "VICTORY!" : o < 0 ? "DEFEAT" : "DRAW", 0, -4, o > 0 ? 0x55FF55 : o < 0 ? 0xFF5555 : 0xFFFFFF);
        pose.popPose();
        gg.drawCenteredString(font, "Victory points: " + result.myVp() + " - " + result.theirVp(), width / 2, (int) cy() + 34, 0xFFFFFF);
        gg.drawCenteredString(font, "Cards were not lost or gained. Grade, foil and rarity don't change a card's strength.", width / 2, (int) cy() + 48, 0xAAAAAA);
    }

    private void drawCard(GuiGraphics gg, CardView c, CardBacks.Theme th, float x, float y, float rotZ, float sc,
                          float sx, boolean front, float dim, float shine) {
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(rotZ));
        float s = scale() * sc;
        pose.scale(Math.max(0.03f, sx) * s, s, 1f);
        if (front) {
            gg.renderItem(c.stack(), -8, -8);
            ShowdownGfx.badge(gg, font, c);
        } else {
            CardBacks.draw(gg, th);
        }
        if (dim > 0.01f) gg.fill(-4, -6, 4, 6, CardGfx.withAlpha(0x000000, (int) (150 * dim)));
        if (front && shine >= 0f && shine <= 1f) {      // a band of light sweeping across the card (32x48 grid)
            pose.pushPose();
            pose.scale(0.25f, 0.25f, 1f);
            int bx = Math.round(-22 + 44 * shine);
            int x0 = Math.max(-16, bx), x1 = Math.min(16, bx + 8);
            if (x1 > x0) gg.fill(x0, -24, x1, 24, CardGfx.withAlpha(0xFFFFFF, 120));
            pose.popPose();
        }
        pose.popPose();
    }

    /** Rotating tapered rays, alternating gold and white. */
    private static void drawRays(GuiGraphics gg, float cx, float cy, float len, int count, float time, float a) {
        PoseStack pose = gg.pose();
        float w = Math.max(2f, len / 14f);
        for (int k = 0; k < count; k++) {
            float angle = k * 360f / count + time * 1.1f;
            int rgb = (k % 2 == 0) ? GOLD : 0xFFFFFF;
            int alpha = (int) (a * 105 * (0.75f + 0.25f * Mth.sin(time * 0.17f + k)));
            pose.pushPose();
            pose.translate(cx, cy, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(angle));
            for (int j = 0; j < 4; j++) {               // wide near the card, thin at the tip
                int hw = Math.max(1, Math.round(w * (1f - j * 0.22f)));
                gg.fill(-hw, Math.round(-len * (j + 1) / 4f), hw, Math.round(-len * j / 4f), CardGfx.withAlpha(rgb, alpha));
            }
            pose.popPose();
        }
    }

    // ---------- 2D spark particle ----------
    private static final class Spark {
        float x, y, dx, dy, scale;
        int color, life, maxLife;
        boolean sparkle;

        Spark(float x, float y, float dx, float dy, int color, float scale, int life, boolean sparkle) {
            this.x = x; this.y = y; this.dx = dx; this.dy = dy; this.color = color;
            this.scale = scale; this.life = life; this.maxLife = life; this.sparkle = sparkle;
        }

        void update() {
            x += dx;
            y += dy;
            dx *= 0.94f;
            dy = dy * 0.94f + (sparkle ? 0f : 0.09f);
            life--;
        }

        void render(GuiGraphics gg) {
            float a = life / (float) maxLife;
            int c = CardGfx.withAlpha(color, (int) (255 * a));
            int sz = Math.max(1, Math.round(scale * (0.4f + 0.6f * a)));
            int ix = (int) x, iy = (int) y;
            if (sparkle) {
                gg.fill(ix - sz, iy, ix + sz + 1, iy + 1, c);
                gg.fill(ix, iy - sz, ix + 1, iy + sz + 1, c);
            } else {
                gg.fill(ix, iy, ix + sz, iy + sz, c);
            }
        }
    }
}
