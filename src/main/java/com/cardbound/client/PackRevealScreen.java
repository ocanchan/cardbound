package com.cardbound.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.cardbound.card.CardInfo;
import com.cardbound.card.CardMeta;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Booster opening: first the pack itself plays a short animation (it drops in, shakes and glows, the top is torn off in a flash of sparks).
 * Then the cards come out ONE AT A TIME in the middle of the screen, sorted by rarity (common, uncommon, rare, epic; full art last
 * within a rarity, foil does not change the order). Click the face-down card: it shakes (longer for rarer cards), flips, then the rarity effects play (rays, glow, sparks,
 * sounds, screen shake, world particles). Click again: it flies away and the next card comes out. After the last one, all cards fly back
 * and line up in a row (two rows for big packs), face up, in the same order: hover one for its name, rarity, strength and set.
 * Click while the pack is still animating to skip to the cards. ESC or the inventory key skips step by step: the pack animation, then
 * straight to the line-up, then closes. The cards are already in your inventory.
 */
public class PackRevealScreen extends Screen {
    private static final int HIDDEN = 0, SHAKING = 1, FLIPPING = 2, DONE = 3, AWAY = 4, GONE = 5, LINED = 6;
    private static final int ENTER_TICKS = 14, AWAY_TICKS = 12, LINE_STAGGER = 3, LINE_TICKS = 18;
    /** Pack animation timeline in ticks: drop in, shake and glow, tear, then the first card starts coming out at DEAL_START. */
    private static final int DROP_END = 12, CHARGE_END = 34, TEAR_END = 44, DEAL_START = 46, FLAP_GONE = 56, PACK_GONE = 58;
    private static final int[] SHAKE_TICKS = {4, 8, 14, 20, 28};
    private static final int[] FLIP_TICKS = {8, 10, 12, 14, 16};
    private static final int[] PALETTE = {0xFFFFFF, 0xFFFF55, 0x55FFFF, 0xFF55FF};

    private final List<ItemStack> cards;
    private final int n;
    private final int[] state, t, shakeLen;
    private final boolean[] quick;
    private final float[] hover;
    private final CardBacks.Theme[] themes;
    /** The real pack sheet of the opened pack's set; null = the pack is drawn in code (old look). */
    private final PackSheetArt art;
    private final List<Spark> sparks = new ArrayList<>();
    private final Random rng = new Random();
    private int age, cameraShake, lastMx, lastMy, clickedCount;
    private int cur, enterAge = DEAL_START;      // the card in the middle, and the tick it started coming out
    private boolean burst, lineup;
    private Button skipButton;

    public PackRevealScreen(List<ItemStack> cards) {
        super(Component.literal("Booster"));
        List<ItemStack> sorted = new ArrayList<>(cards);
        sorted.sort(Comparator.<ItemStack>comparingInt(PackRevealScreen::baseTier)
                .thenComparingInt(c -> CardInfo.isFullArt(c) ? 1 : 0));            // foil does not change the order; stable: equal cards keep the pack's order
        this.cards = sorted;
        this.n = sorted.size();
        this.state = new int[n];
        this.t = new int[n];
        this.shakeLen = new int[n];
        this.quick = new boolean[n];
        this.hover = new float[n];
        this.themes = new CardBacks.Theme[n];
        for (int i = 0; i < n; i++) this.themes[i] = CardBacks.themeOf(sorted.get(i));
        this.art = PackSheetArt.load(PackSheetArt.setOf(sorted));
    }

    // ---------- rarity helpers ----------
    private static int baseTier(ItemStack s) {
        return Mth.clamp(s.getRarity().ordinal(), 0, 3);          // item rarity: common, uncommon, rare, epic
    }

    /** 0 common .. 3 epic, 4 = foil on top of that. */
    private static int tier(ItemStack s) {
        int tr = baseTier(s);
        if (CardMeta.foil(s) > 0) tr++;
        return Math.min(tr, 4);
    }

    private static int color(ItemStack s, float time, int k, int count) {
        if (tier(s) >= 4) return Mth.hsvToRgb(((time * 0.01f) + k / (float) Math.max(1, count)) % 1f, 0.55f, 1f);
        return PALETTE[baseTier(s)];
    }

    // ---------- layout ----------
    /** The pack's size (also what the pack animation is drawn at). */
    private int size() {
        int s = (int) Mth.clamp(Math.min(width * 0.16f, height * 0.40f), 44, 130); // card = 8x12 of a size x size slot
        return (int) Math.min(s, (width * 0.92f) / (n * 0.72f));
    }

    /** The card in the middle: big. Card = 8x12 of a size x size slot, so its height is 0.75 * size. */
    private float bigSize() { return Mth.clamp(Math.min(height * 0.58f, width * 0.40f), 64, 190); }

    private int rows() { return n > 10 ? 2 : 1; }
    private int perRow() { return (n + rows() - 1) / rows(); }

    /** Size of the cards in the final line-up. */
    private float lineSize() {
        float s = Mth.clamp(Math.min(width * 0.16f, height * (rows() == 2 ? 0.27f : 0.40f)), 44, 130);
        return Math.min(s, (width * 0.92f) / (perRow() * 0.72f));
    }

    private float slotX(int i) {
        int pr = perRow(), inRow = Math.min(pr, n - (i / pr) * pr);
        float sp = lineSize() * 0.72f;
        return width / 2f - sp * (inRow - 1) / 2f + (i % pr) * sp;
    }

    private float slotY(int i) {
        if (rows() == 1) return height * 0.5f;
        return height * 0.5f + (i / perRow() == 0 ? -1f : 1f) * lineSize() * 0.42f;
    }

    private boolean hitCenter(double mx, double my) {
        float s = bigSize();
        return Math.abs(mx - width / 2f) <= s * 0.27 && Math.abs(my - height / 2f) <= s * 0.40;
    }

    private boolean hitLine(int i, double mx, double my) {
        float s = lineSize();
        return Math.abs(mx - slotX(i)) <= s * 0.27 && Math.abs(my - slotY(i)) <= s * 0.40;
    }

    private boolean enteredCur() { return cur < n && state[cur] == HIDDEN && age - enterAge >= ENTER_TICKS; }

    // ---------- setup ----------
    @Override
    protected void init() {
        skipButton = addRenderableWidget(Button.builder(Component.literal("Reveal all"), b -> { if (lineup) onClose(); else skipToLineup(); })
                .bounds(width - 74, height - 26, 66, 18).build());
    }

    @Override
    public boolean isPauseScreen() { return false; }

    private void startReveal(int i, boolean fast) {
        CardGfx.playClick(0.9f + 0.08f * Math.min(clickedCount, 8));
        clickedCount++;
        state[i] = SHAKING;
        t[i] = 0;
        quick[i] = fast;
        shakeLen[i] = fast ? 1 : SHAKE_TICKS[tier(cards.get(i))];
    }

    /** The shown card flies away and the next one comes out. */
    private void sendAway(int i) {
        state[i] = AWAY;
        t[i] = 0;
        cur = i + 1;
        enterAge = age + 4;
        CardGfx.playClick(1.3f);
        ui(SoundEvents.BOOK_PAGE_TURN, 1.4f, 0.6f);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (age < DEAL_START) { age = DEAL_START; return true; }          // skip the pack animation
        if (lineup || cur >= n) return false;
        int st = state[cur];
        if (st == HIDDEN && enteredCur()) { startReveal(cur, false); return true; }
        if ((st == SHAKING || st == FLIPPING) && !quick[cur]) {            // impatient: finish the flip faster
            quick[cur] = true;
            if (st == SHAKING) { state[cur] = FLIPPING; t[cur] = 0; ui(SoundEvents.BOOK_PAGE_TURN, 1.2f, 1f); }
            return true;
        }
        if (st == DONE && t[cur] >= 6) { sendAway(cur); return true; }
        return false;
    }

    // ---------- skipping ----------
    /** Every card that was not shown yet is revealed at once and all of them fly into the line-up. */
    private void skipToLineup() {
        if (lineup) return;
        if (age < DEAL_START) age = DEAL_START;
        int best = -1;
        for (int i = 0; i < n; i++) if (state[i] != AWAY && state[i] != GONE) best = Math.max(best, tier(cards.get(i)));
        clickedCount = n;
        startLineup();
        if (best >= 0) ui(best >= 3 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.EXPERIENCE_ORB_PICKUP, best >= 3 ? 1.3f : 1.1f, 1f);
    }

    private void startLineup() {
        lineup = true;
        cur = n;
        for (int i = 0; i < n; i++) { state[i] = LINED; t[i] = 0; }
        ui(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1f);
        ui(SoundEvents.BOOK_PAGE_TURN, 0.8f, 0.8f);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE || Minecraft.getInstance().options.keyInventory.matches(key, scan)) {
            if (age < DEAL_START) age = DEAL_START;                  // 1st: skip the pack animation
            else if (!lineup) skipToLineup();                        // 2nd: every card, lined up
            else onClose();                                          // 3rd: close
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    // ---------- tick ----------
    @Override
    public void tick() {
        age++;
        if (cameraShake > 0) cameraShake--;
        packTick();
        if (skipButton != null) skipButton.setMessage(Component.literal(lineup ? "Close" : "Reveal all"));
        boolean anyAway = false;
        for (int i = 0; i < n; i++) {
            ItemStack s = cards.get(i);
            int tr = tier(s);
            t[i]++;
            if (state[i] == SHAKING) {
                if (tr >= 2 && age % 2 == 0) shakeParticles(i, tr);
                if (t[i] >= shakeLen[i]) {
                    state[i] = FLIPPING;
                    t[i] = 0;
                    ui(SoundEvents.BOOK_PAGE_TURN, 1.2f, 1f);
                }
            } else if (state[i] == FLIPPING) {
                if (t[i] >= (quick[i] ? 6 : FLIP_TICKS[tr])) {
                    state[i] = DONE;
                    t[i] = 0;
                    revealEffects(i, tr);
                }
            } else if (state[i] == AWAY) {
                if (t[i] >= AWAY_TICKS) state[i] = GONE; else anyAway = true;
            }
            boolean over = (state[i] == HIDDEN && i == cur && enteredCur() && hitCenter(lastMx, lastMy))
                    || (state[i] == LINED && t[i] >= LINE_STAGGER * i + LINE_TICKS && hitLine(i, lastMx, lastMy));
            hover[i] += ((over ? 1f : 0f) - hover[i]) * 0.35f;
        }
        if (!lineup && cur >= n && !anyAway && age >= DEAL_START) startLineup();       // the last card is gone: bring them all back
        sparks.removeIf(sp -> { sp.update(); return sp.life <= 0; });
    }

    // ---------- pack animation ----------
    private CardBacks.Theme packTheme() {
        CardBacks.Theme t = n > 0 ? themes[0] : CardBacks.BASE;
        return t == null || (t.field() == 0 && t.rim() == 0) ? CardBacks.BASE : t;      // picture/custom backs have no colours: use the base ones
    }

    private float packTopY() { return height / 2f - size() * 0.52f; }

    private void packTick() {
        if (age == 1) ui(SoundEvents.ITEM_PICKUP, 0.7f, 1f);
        if (age == DROP_END) ui(SoundEvents.WOOL_PLACE, 0.8f, 1f);
        if (age > DROP_END && age < CHARGE_END && age % 4 == 0)
            ui(SoundEvents.NOTE_BLOCK_CHIME.value(), 0.6f + (age - DROP_END) * 0.035f, 0.6f);
        if (age > 22 && age < CHARGE_END && age % 2 == 0) {                               // light leaks out of the top
            int col = packTheme().emblem() & 0xFFFFFF;
            float x = width / 2f + (rng.nextFloat() - 0.5f) * size() * 0.6f;
            sparks.add(new Spark(x, packTopY() + 4, (rng.nextFloat() - 0.5f) * 0.8f, -0.8f - rng.nextFloat(), col, 2f, 16 + rng.nextInt(8), true));
        }
        if (age == CHARGE_END) { ui(SoundEvents.WOOL_BREAK, 0.7f, 1f); ui(SoundEvents.BOOK_PAGE_TURN, 0.5f, 1f); }
        if (age >= DEAL_START - 2 && !burst) burstEffects();
    }

    private void burstEffects() {
        burst = true;
        int col = packTheme().emblem() & 0xFFFFFF;
        float cx = width / 2f, cy = packTopY() + 6;
        for (int k = 0; k < 44; k++) {
            float ang = -Mth.PI * (0.05f + 0.9f * rng.nextFloat()), sp = 1.5f + rng.nextFloat() * 3.5f;
            sparks.add(new Spark(cx + (rng.nextFloat() - 0.5f) * size() * 0.6f, cy, Mth.cos(ang) * sp, Mth.sin(ang) * sp,
                    rng.nextInt(3) == 0 ? 0xFFFFFF : col, 2f + rng.nextFloat() * 3f, 18 + rng.nextInt(20), rng.nextBoolean()));
        }
        ui(SoundEvents.FIREWORK_ROCKET_BLAST, 1.1f, 0.8f);
        ui(SoundEvents.AMETHYST_BLOCK_BREAK, 1.2f, 1f);
        cameraShake = Math.max(cameraShake, 6);
    }

    private static int opaque(int c) { return c | 0xFF000000; }

    /** Fills a rectangle of the pack (in pack units) but only the part between yMin and yMax, so the body and the torn-off top can be drawn apart. */
    private static void pf(GuiGraphics gg, int x0, int y0, int x1, int y1, int yMin, int yMax, int color) {
        y0 = Math.max(y0, yMin);
        y1 = Math.min(y1, yMax);
        if (y1 > y0 && x1 > x0) gg.fill(x0, y0, x1, y1, color);
    }

    /** The pack art, 24 x 34 units around 0/0, clipped to yMin..yMax (the top flap is -17..-12). */
    private static void packArt(GuiGraphics gg, CardBacks.Theme th, float time, int yMin, int yMax) {
        int outline = opaque(th.outline()), rim = opaque(th.rim()), field = opaque(th.field()), panel = opaque(th.panel()), emblem = opaque(th.emblem());
        pf(gg, -12, -17, 12, 17, yMin, yMax, outline);
        pf(gg, -11, -16, 11, 16, yMin, yMax, field);
        pf(gg, -11, -16, -9, 16, yMin, yMax, rim);
        pf(gg, 9, -16, 11, 16, yMin, yMax, rim);
        pf(gg, -11, -16, 11, -12, yMin, yMax, panel);                                     // sealed crimps
        pf(gg, -11, 12, 11, 16, yMin, yMax, panel);
        for (int x = -10; x < 10; x += 2) {
            pf(gg, x, -16, x + 1, -12, yMin, yMax, rim);
            pf(gg, x, 12, x + 1, 16, yMin, yMax, rim);
        }
        pf(gg, -9, -9, 9, 9, yMin, yMax, panel);                                          // label
        pf(gg, -9, -9, 9, -8, yMin, yMax, emblem);
        pf(gg, -9, 8, 9, 9, yMin, yMax, emblem);
        for (int dy = -5; dy <= 5; dy++) {                                                // diamond
            int half = 5 - Math.abs(dy);
            pf(gg, -half, dy, half + 1, dy + 1, yMin, yMax, emblem);
        }
        for (int dy = -2; dy <= 2; dy++) {
            int half = 2 - Math.abs(dy);
            pf(gg, -half, dy, half + 1, dy + 1, yMin, yMax, outline);
        }
        int shine = (int) ((time * 0.35f) % 40f) - 14;                                    // a light stripe sliding over the foil
        for (int y = -16; y < 16; y++) {
            int x0 = Math.max(-11, shine + y / 2), x1 = Math.min(11, shine + y / 2 + 3);
            if (x1 > x0) pf(gg, x0, y, x1, y + 1, yMin, yMax, CardGfx.withAlpha(0xFFFFFF, 55));
        }
    }

    private void drawPack(GuiGraphics gg, float time, float pt) {
        float a = age + pt;
        if (a >= PACK_GONE) return;
        if (art != null) { drawSheetPack(gg, time, pt); return; }
        PoseStack pose = gg.pose();
        CardBacks.Theme th = packTheme();
        int size = size();
        float k = size * 1.05f / 34f;

        // drop in from the top (eases out, squashes a little on landing)
        float dp = Mth.clamp(a / DROP_END, 0f, 1f), e = 1f - (1f - dp) * (1f - dp) * (1f - dp);
        float cx = width / 2f, cy = Mth.lerp(e, -size * 1.3f, height / 2f);
        float charge = Mth.clamp((a - DROP_END) / (CHARGE_END - DROP_END), 0f, 1f);
        float tear = Mth.clamp((a - CHARGE_END) / (TEAR_END - CHARGE_END), 0f, 1f);
        float fly = Mth.clamp((a - TEAR_END) / (FLAP_GONE - TEAR_END), 0f, 1f);
        float rotZ = charge > 0 && tear <= 0 ? Mth.sin(a * 1.6f) * (1f + 7f * charge) : 0f;
        float offX = charge > 0 ? Mth.sin(a * 2.9f) * (0.5f + 2.5f * charge) : 0f;
        float squash = 1f - 0.08f * Mth.sin(Mth.clamp((a - DROP_END + 2) / 5f, 0f, 1f) * Mth.PI);
        float grow = 1f + 0.06f * charge;
        float bodyShrink = a > DEAL_START ? 1f - Mth.clamp((a - DEAL_START) / (PACK_GONE - DEAL_START), 0f, 1f) : 1f;

        int glowCol = th.emblem() & 0xFFFFFF;
        int glowStrength = (int) (10 + 50 * charge + 30 * tear);
        if (a > DROP_END && bodyShrink > 0.2f) CardGfx.glow(gg, (int) cx, (int) cy, (int) (size * 0.36f), (int) (size * 0.52f), glowCol, time, (int) (glowStrength * bodyShrink));

        // body (everything below the top crimp), with a jagged edge where the top was torn off
        pose.pushPose();
        pose.translate(cx + offX, cy + (1f - bodyShrink) * size * 0.3f, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(rotZ));
        float sc = k * grow * bodyShrink;
        pose.scale(sc, sc * squash, 1f);
        packArt(gg, th, time, -11, 17);
        if (tear > 0) {
            int tearX = (int) Mth.lerp(tear, -12f, 12f), glow = opaque(th.emblem());
            gg.fill(-12, -13, Math.min(tearX, 12), -11, CardGfx.withAlpha(0xFFFFFF, 200));       // light along the tear
            for (int x = -11; x < Math.min(tearX, 11); x += 2) {
                int hh = 1 + Math.abs((x * 37 + 11) % 3);
                gg.fill(x, -12 - hh, x + 2, -11, opaque(th.field()));
                gg.fill(x, -12 - hh - 1, x + 2, -12 - hh, opaque(th.outline()));
            }
            gg.fill(-11, -13, Math.min(tearX, 11), -12, glow);
        }
        pose.popPose();

        // the top: tilts open from the right edge as it tears, then flies away
        if (fly < 1f) {
            pose.pushPose();
            pose.translate(cx + offX + fly * fly * size * 1.3f, cy - fly * fly * size * 1.4f - tear * size * 0.03f, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(rotZ + fly * fly * 260f));
            pose.scale(k * grow, k * grow * squash, 1f);
            pose.translate(11f, -12f, 0f);
            pose.mulPose(Axis.ZP.rotationDegrees(30f * tear));
            pose.translate(-11f, 12f, 0f);
            packArt(gg, th, time, -17, -11);
            pose.popPose();
        }
    }

    // ---------- the pack drawn from its real texture sheet ----------
    private static float easeOutCubic(float x) { float u = 1f - x; return 1f - u * u * u; }

    /**
     * Totem-style pop with the real pack art: the pack scales in from the middle of the screen with an overshoot, turns once on its vertical
     * axis (front, side, back, side: the faces are the sheet regions, squeezed like a turning card), bobs, then shakes and glows. Then it faces
     * front, the top crimp strip is ripped off (it tilts open from the right and flies away), a flash, and the cards come out as before.
     * Same timeline as the code-drawn pack, so nothing else in the screen changes.
     */
    private void drawSheetPack(GuiGraphics gg, float time, float pt) {
        float a = age + pt;
        PoseStack pose = gg.pose();
        int size = size();
        float k = size * 1.25f / PackSheetArt.H;

        float pp = Mth.clamp(a / DROP_END, 0f, 1f), bk = pp - 1f;
        float popScale = 1f + 2.70158f * bk * bk * bk + 1.70158f * bk * bk;                 // ease-out-back: overshoots, then settles at 1
        float charge = Mth.clamp((a - DROP_END) / (CHARGE_END - DROP_END), 0f, 1f);
        float tear = Mth.clamp((a - CHARGE_END) / (TEAR_END - CHARGE_END), 0f, 1f);
        float fly = Mth.clamp((a - TEAR_END) / (FLAP_GONE - TEAR_END), 0f, 1f);
        float spin = easeOutCubic(Mth.clamp(a / (CHARGE_END - 8f), 0f, 1f));
        float yaw = Mth.TWO_PI * spin;                                                       // one full turn, ends facing front
        float bob = Mth.sin(a * 0.22f) * size * 0.025f * (1f - tear);
        float cx = width / 2f, cy = height / 2f - size * 0.02f + bob;
        float rotZ = (charge > 0 && tear <= 0 ? Mth.sin(a * 1.6f) * (1f + 7f * charge) : 0f) + Mth.sin(a * 0.35f) * 4f * (1f - spin);
        float offX = charge > 0 ? Mth.sin(a * 2.9f) * (0.5f + 2.5f * charge) : 0f;
        float grow = 1f + 0.06f * charge;
        float bodyShrink = a > DEAL_START ? 1f - Mth.clamp((a - DEAL_START) / (PACK_GONE - DEAL_START), 0f, 1f) : 1f;

        int glowCol = packTheme().emblem() & 0xFFFFFF;
        int glowStrength = (int) (10 + 50 * charge + 30 * tear);
        if (a > DROP_END && bodyShrink > 0.2f) CardGfx.glow(gg, (int) cx, (int) cy, (int) (size * 0.36f), (int) (size * 0.52f), glowCol, time, (int) (glowStrength * bodyShrink));

        boolean ripping = a >= CHARGE_END;
        float sc = k * popScale * grow * bodyShrink;

        pose.pushPose();                                                                     // the pack (without its top once ripping starts)
        pose.translate(cx + offX, cy + (1f - bodyShrink) * size * 0.3f, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(rotZ));
        pose.scale(sc, sc, 1f);
        drawBox(gg, ripping ? 0f : yaw, !ripping);
        if (tear > 0) {
            int tearX = (int) Mth.lerp(tear, -4f, 4f);
            for (int x = -4; x < tearX; x++) {                                               // ragged rest of the crimp left on the pouch
                int hh = Math.floorMod(x * 37 + 11, 3);
                if (hh > 0) gg.fill(x, PackSheetArt.POUCH_TOP - hh, x + 1, PackSheetArt.POUCH_TOP, art.edge);
            }
            if (tearX > -4) gg.fill(-4, PackSheetArt.POUCH_TOP, tearX, PackSheetArt.POUCH_TOP + 1, CardGfx.withAlpha(0xFFFFFF, 150));   // light along the tear
        }
        pose.popPose();

        if (ripping && fly < 1f) {                                                           // the top strip: tilts open from the right edge, then flies away
            pose.pushPose();
            pose.translate(cx + offX + fly * fly * size * 1.3f, cy - fly * fly * size * 1.4f - tear * size * 0.03f, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(rotZ + fly * fly * 260f));
            pose.scale(k * popScale * grow, k * popScale * grow, 1f);
            pose.translate(4f, PackSheetArt.POUCH_TOP, 0f);
            pose.mulPose(Axis.ZP.rotationDegrees(30f * tear));
            pose.translate(-4f, -PackSheetArt.POUCH_TOP, 0f);
            facePart(gg, -4f, 8f, PackSheetArt.CRIMP_TOP, PackSheetArt.POUCH_TOP - 2);
            pose.popPose();
        }
    }

    /**
     * The pack as a box turned by yaw (radians) around its vertical axis, 8 wide, 2 thick, drawn in pack units around 0/0 with an orthographic
     * projection: the visible big face (front or back) is 8*|cos| wide, the visible side 2*|sin| wide. Back faces are skipped.
     */
    private void drawBox(GuiGraphics gg, float yaw, boolean withTop) {
        float c = Mth.cos(yaw), s = Mth.sin(yaw);
        int[] top = PackSheetArt.CRIMP_TOP, bottom = PackSheetArt.CRIMP_BOTTOM;
        int topY = PackSheetArt.POUCH_TOP - 2, pouchY = PackSheetArt.POUCH_TOP, bottomY = PackSheetArt.POUCH_BOTTOM;
        if (c > 0.02f) {                                                                     // front: spans -4c+s .. 4c+s
            float x0 = -4f * c + s;
            facePart(gg, x0, 8f * c, PackSheetArt.FRONT, pouchY);
            facePart(gg, x0, 8f * c, bottom, bottomY);
            if (withTop) facePart(gg, x0, 8f * c, top, topY);
        } else if (c < -0.02f) {                                                             // back: spans 4c-s .. -4c-s
            float x0 = 4f * c - s;
            facePart(gg, x0, -8f * c, PackSheetArt.BACK, pouchY);
            facePart(gg, x0, -8f * c, bottom, bottomY);
            if (withTop) facePart(gg, x0, -8f * c, top, topY);
        }
        if (s > 0.02f) sidePart(gg, -4f * c - s, 2f * s, PackSheetArt.SIDE_L, withTop);       // left side, back edge to front edge
        else if (s < -0.02f) sidePart(gg, 4f * c + s, -2f * s, PackSheetArt.SIDE_R, withTop); // right side, front edge to back edge
    }

    /** One region drawn at x0 with the given width (pack units) and its top at y; the height is the region's own. */
    private void facePart(GuiGraphics gg, float x0, float w, int[] region, int y) {
        if (w < 0.02f) return;
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(x0, 0, 0);
        pose.scale(w / region[2], 1f, 1f);
        art.blit(gg, region, y);
        pose.popPose();
    }

    /** A side face (the pouch) plus the flat EDGE colour on the crimp rows above and below it. */
    private void sidePart(GuiGraphics gg, float x0, float w, int[] region, boolean withTop) {
        facePart(gg, x0, w, region, PackSheetArt.POUCH_TOP);
        if (w < 0.02f) return;
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(x0, 0, 0);
        pose.scale(w, 1f, 1f);
        gg.fill(0, PackSheetArt.POUCH_BOTTOM, 1, PackSheetArt.POUCH_BOTTOM + 2, art.edge);
        if (withTop) gg.fill(0, PackSheetArt.POUCH_TOP - 2, 1, PackSheetArt.POUCH_TOP, art.edge);
        pose.popPose();
    }

    // ---------- effects ----------
    private static void ui(SoundEvent e, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, volume));
    }

    private void shakeParticles(int i, int tr) {
        float cx = width / 2f, cy = height / 2f, big = bigSize();
        int col = color(cards.get(i), age, i, n);
        for (int k = 0; k < 2; k++) {
            float ang = rng.nextFloat() * Mth.TWO_PI;
            sparks.add(new Spark(cx + Mth.cos(ang) * big * 0.25f, cy + Mth.sin(ang) * big * 0.375f,
                    Mth.cos(ang) * 1.2f, Mth.sin(ang) * 1.2f - 0.3f, col, 2f + rng.nextFloat() * 2f, 14 + rng.nextInt(10), tr >= 3));
        }
    }

    private void revealEffects(int i, int tr) {
        ItemStack s = cards.get(i);
        float cx = width / 2f, cy = height / 2f;

        // spark burst
        int count = 8 + tr * 10;
        for (int k = 0; k < count; k++) {
            float ang = rng.nextFloat() * Mth.TWO_PI, sp = 1.2f + rng.nextFloat() * (2f + tr);
            sparks.add(new Spark(cx, cy, Mth.cos(ang) * sp, Mth.sin(ang) * sp, color(s, age, k, count),
                    2f + rng.nextFloat() * 3f, 18 + rng.nextInt(24), tr >= 2 && rng.nextBoolean()));
        }
        // sounds
        switch (tr) {
            case 0 -> ui(SoundEvents.ITEM_PICKUP, 1.2f, 1f);
            case 1 -> { ui(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f, 1f); ui(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1f); }
            case 2 -> { ui(SoundEvents.PLAYER_LEVELUP, 1.4f, 1f); ui(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.5f, 1f); }
            case 3 -> { ui(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1f);
                        ui(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.0f, 1f); ui(SoundEvents.NOTE_BLOCK_BELL.value(), 1.2f, 1f); }
            default -> { ui(SoundEvents.BEACON_ACTIVATE, 1.2f, 1f); ui(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.9f, 1f);
                         ui(SoundEvents.LIGHTNING_BOLT_THUNDER, 1.0f, 0.35f); }
        }
        // screen shake
        if (tr >= 2) cameraShake = Math.max(cameraShake, tr >= 4 ? 14 : tr == 3 ? 10 : 5);
        // particles in the real world behind the GUI
        Minecraft mc = Minecraft.getInstance();
        if (tr >= 1 && mc.level != null && mc.player != null) {
            Vec3 base = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(2.2));
            var type = tr >= 3 ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.HAPPY_VILLAGER;
            for (int k = 0; k < 6 + tr * 6; k++) {
                mc.level.addParticle(type, base.x + (rng.nextDouble() - 0.5), base.y + (rng.nextDouble() - 0.5),
                        base.z + (rng.nextDouble() - 0.5), (rng.nextDouble() - 0.5) * 0.2, rng.nextDouble() * 0.2,
                        (rng.nextDouble() - 0.5) * 0.2);
            }
        }
    }

    // ---------- render ----------
    @Override
    public void render(GuiGraphics gg, int mx, int my, float pt) {
        lastMx = mx;
        lastMy = my;
        float time = age + pt;
        PoseStack pose = gg.pose();

        pose.pushPose();
        if (cameraShake > 0) {
            float m = cameraShake * 0.35f;
            pose.translate((rng.nextFloat() - 0.5f) * m * 2, (rng.nextFloat() - 0.5f) * m * 2, 0);
        }
        gg.fill(-20, -20, width + 20, height + 20, 0x55000000); // light dim, world stays visible

        int top = (int) (height * 0.07f);
        if (age < DEAL_START) gg.drawCenteredString(font, "Opening booster...  (ESC to skip)", width / 2, top, 0xFFFFFF);
        else if (lineup) gg.drawCenteredString(font, "Booster opened! Hover a card for details, ESC to close", width / 2, top, 0xFFFF55);
        else {
            String hint = cur < n && state[cur] == DONE ? "Click for the next card" : "Click the card to reveal it";
            gg.drawCenteredString(font, "Card " + Math.min(cur + 1, n) + " of " + n + "   |   " + hint + "   (ESC shows them all)", width / 2, top, 0xFFFFFF);
        }

        drawPack(gg, time, pt);
        for (int i = 0; i < n; i++) if (state[i] == AWAY || state[i] == LINED) drawCard(gg, i, time, pt);   // flying and lined cards behind the one in the middle
        if (cur < n) drawCard(gg, cur, time, pt);
        float fl = time - (DEAL_START - 2);                                                  // flash when the pack bursts open
        if (fl >= 0f && fl < 8f) gg.fill(-20, -20, width + 20, height + 20, CardGfx.withAlpha(0xFFFFFF, (int) (110 * (1f - fl / 8f))));

        if (!lineup && cur < n && state[cur] == DONE) {                                      // name and rarity under the shown card
            ItemStack s = cards.get(cur);
            int y = (int) (height / 2f + bigSize() * 0.375f + 8);
            gg.drawCenteredString(font, s.getHoverName().copy().withStyle(s.getRarity().color), width / 2, y, 0xFFFFFF);
            gg.drawCenteredString(font, CardInfo.rarityStrengthLine(s), width / 2, y + 11, 0xFFAAAAAA);
            if (CardMeta.foil(s) > 0)                                                        // only this card, and only once it is face up
                gg.drawCenteredString(font, Component.literal("FOIL!").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(Mth.hsvToRgb((time * 0.02f) % 1f, 0.55f, 1f))), width / 2, y + 22, 0xFFFFFF);
        }

        pose.pushPose();
        pose.translate(0, 0, 200);
        for (Spark sp : sparks) sp.render(gg);
        pose.popPose();
        pose.popPose();

        super.render(gg, mx, my, pt);

        if (lineup) {
            for (int i = 0; i < n; i++)
                if (state[i] == LINED && t[i] >= LINE_STAGGER * i + LINE_TICKS && hitLine(i, mx, my)) gg.renderComponentTooltip(font, CardInfo.tooltip(cards.get(i)), mx, my);
        } else if (cur < n && state[cur] == DONE && hitCenter(mx, my)) {
            gg.renderComponentTooltip(font, CardInfo.tooltip(cards.get(cur)), mx, my);
        }
    }

    private void drawCard(GuiGraphics gg, int i, float time, float pt) {
        ItemStack s = cards.get(i);
        int st = state[i], tr = tier(s);
        if (st == GONE) return;

        if (st == LINED) {                                                                   // fly back from the middle into the row
            float ls = lineSize(), big = bigSize();
            float p = Mth.clamp((t[i] + pt - i * LINE_STAGGER) / LINE_TICKS, 0f, 1f);
            if (p <= 0f) return;
            float e = 1f - (1f - p) * (1f - p) * (1f - p);
            float cx = Mth.lerp(e, width / 2f, slotX(i));
            float y = Mth.lerp(e, height / 2f, slotY(i)) - 5f * hover[i] - Mth.sin(p * Mth.PI) * ls * 0.35f;
            float sc = Mth.lerp(e, big / ls, 1f);
            drawCardAt(gg, s, i, cx, y, ls, sc, 0f, 1f, true, p >= 1f ? Math.min(1f, (t[i] + pt - i * LINE_STAGGER - LINE_TICKS) / 8f) : 0f, time);
            return;
        }
        if (st == AWAY) {                                                                    // up and off to the right, spinning
            float big = bigSize(), a = Mth.clamp((t[i] + pt) / AWAY_TICKS, 0f, 1f), e = a * a;
            float cx = width / 2f + e * width * 0.55f, y = height / 2f - e * height * 0.75f;
            drawCardAt(gg, s, i, cx, y, big, 1f - 0.45f * e, e * 50f, 1f, true, 0f, time);
            return;
        }
        if (i != cur) return;                                                                // waiting cards are not drawn

        // the card in the middle: comes out of the torn pack, then shakes, flips and shows its effects
        float big = bigSize();
        float p = Mth.clamp((age + pt - enterAge) / ENTER_TICKS, 0f, 1f);
        if (p <= 0f) return;
        float e = 1f - (1f - p) * (1f - p) * (1f - p);
        float y = height / 2f - 5f * hover[i] - Mth.sin(p * Mth.PI) * big * 0.12f;
        float sc = Mth.lerp(e, 0.3f, 1f);
        float rotZ = 0, offX = 0, flipP = 0;
        if (st == SHAKING) {
            float tt = t[i] + pt, k = tt / Math.max(1, shakeLen[i]);
            rotZ = Mth.sin(tt * 1.9f) * (3f + 9f * k);
            offX = Mth.sin(tt * 3.1f) * 2f * k;
        } else if (st == FLIPPING) {
            flipP = Mth.clamp((t[i] + pt) / (quick[i] ? 6f : FLIP_TICKS[tr]), 0f, 1f);
        } else if (st == DONE) {
            flipP = 1f;
        }
        float sx = Math.max(0.03f, Math.abs(Mth.cos(flipP * (float) Math.PI)));
        float pop = 1f + 0.15f * Mth.sin(flipP * (float) Math.PI);
        drawCardAt(gg, s, i, width / 2f + offX, y, big, sc * pop, rotZ, sx, flipP > 0.5f, st == DONE ? Math.min(1f, (t[i] + pt) / 8f) : 0f, time);
    }

    /** One card (face up or its back) at cx/y, in a size x size slot scaled by sc; fx = how strongly the rarity rays and glow show behind it. */
    private void drawCardAt(GuiGraphics gg, ItemStack s, int i, float cx, float y, float size, float sc, float rotZ, float sx, boolean front, float fx, float time) {
        PoseStack pose = gg.pose();
        int tr = tier(s);
        if (fx > 0f && tr >= 1) {
            drawRays(gg, s, cx, y, (int) size, tr, fx, time);
            CardGfx.glow(gg, (int) cx, (int) y, (int) (size / 4), (int) (size * 0.375f), tr >= 4 ? 0xFFD24D : PALETTE[baseTier(s)], time, (int) (fx * (22 + 18 * tr)));
        }
        pose.pushPose();
        pose.translate(cx, y, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(rotZ));
        float scale = size / 16f * sc;
        pose.scale(sx * scale, scale, 1f);
        if (front) {
            gg.renderItem(s, -8, -8);
        } else {
            CardBacks.draw(gg, themes[i]);
            if (hover[i] > 0.01f) gg.fill(-4, -6, 4, 6, CardGfx.withAlpha(0xFFFFFF, (int) (60 * hover[i])));
        }
        pose.popPose();
    }

    private void drawRays(GuiGraphics gg, ItemStack s, float cx, float cy, int size, int tr, float a, float time) {
        PoseStack pose = gg.pose();
        int count = tr == 1 ? 6 : tr == 2 ? 9 : tr == 3 ? 12 : 16;
        float len = size * (0.62f + 0.12f * tr);
        float w = Math.max(2f, size / 14f) * (1f + tr * 0.2f);
        for (int k = 0; k < count; k++) {
            float angle = k * 360f / count + time * (0.6f + tr * 0.25f);
            int rgb = color(s, time, k, count);
            int alpha = (int) (a * (70 + 40 * tr) * (0.75f + 0.25f * Mth.sin(time * 0.15f + k)));
            pose.pushPose();
            pose.translate(cx, cy, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(angle));
            for (int j = 0; j < 4; j++) { // tapered: wide at the card, thin at the tip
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
            dx *= 0.95f;
            dy = dy * 0.95f + (sparkle ? 0f : 0.08f);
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
