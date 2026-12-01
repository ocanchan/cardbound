package com.cardbound.arena.client;

import com.cardbound.Cardbound;
import com.cardbound.CardProfiles;
import com.cardbound.api.AbilityDef;
import com.cardbound.api.CardProfile;
import com.cardbound.arena.ArenaMatch;
import com.cardbound.arena.net.ArenaActionPacket;
import com.cardbound.arena.net.ArenaSyncPacket;
import com.cardbound.arena.net.ArenaSyncPacket.Death;
import com.cardbound.arena.net.ArenaSyncPacket.Hit;
import com.cardbound.arena.net.ArenaSyncPacket.Loc;
import com.cardbound.arena.net.ArenaSyncPacket.Result;
import com.cardbound.arena.net.ArenaSyncPacket.Slot;
import com.cardbound.client.CardBacks;
import com.cardbound.client.CardGfx;
import com.cardbound.data.FrameworkData;
import com.cardbound.net.FrameworkNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The 3-location battle arena (Marvel Snap style) with ATTACK / HP cards.
 * <pre>
 *   | location 1 | location 2 | location 3 |
 *   |   [e][e]   |   [e][e]   |   [e][e]   |   enemy zone: 2x2 cards, shown UPSIDE DOWN (they sit across the table)
 *   |   [e][e]   |   [e][e]   |   [e][e]   |
 *   |  (name)    |  (name)    |  (name)    |   location name plate (+ total HP each side still holds there)
 *   |   [y][y]   |   [y][y]   |   [y][y]   |   your zone: 2x2 cards
 *   |   [y][y]   |   [y][y]   |   [y][y]   |
 *   |        your hand (fan)      [End Turn] |   (drawn over the background, which fills the whole screen)
 * </pre>
 * Every turn plays: DEPLOY (you secretly place a card) -> REVEAL (the cards placed this turn flip over) ->
 * BATTLE (one combat round: every card lunges at an enemy card, damage numbers pop, cards at 0 HP are defeated).
 * Red chip on a card = attack, green chip = HP (amber when damaged, grey when defeated).
 * The screen only draws what the server last told it ({@link ArenaSyncPacket}) and sends {@link ArenaActionPacket}s.
 * The server sends the HP AFTER the round together with the list of hits; this class plays the hits back and
 * shows the HP "as of now" while they land ({@link #shownHp}).
 */
public class ArenaScreen extends Screen {
    private static final int GOLD = 0xFFD24D;
    private static final int FLIP_T = 14;           // ticks one card takes to flip
    private static final int IMPACT_T = 9;          // ticks from the start of a lunge until the hit lands
    private static final int POP_T = 26;            // how long a damage number floats
    private static final int FLY_T = 14;            // a defeated card flies to the graveyard in this many ticks
    private static final int PLACE_T = 10;          // a card you just played flies from your hand to its slot in this many ticks
    private static final int COL_GAP = 14, ROW_GAP = 10, PLATE_GAP = 8;   // pixels between cards / between a zone and the name plate
    private static final String[] PHASES = {"DEPLOY", "REVEAL", "BATTLE"};

    private ArenaSyncPacket data;
    private boolean cancelled;
    private String cancelMsg = "";
    private int age, ticksLeft;
    private int shake;

    // reveal animation: tick at which each [location][side 0 = mine, 1 = theirs][slot] card starts flipping (-1 = none)
    private final int[][][] flipAt = new int[8][2][8];
    private int revealEnd;

    // phase banner
    private String lastPhaseKey = "";
    private String bannerText = "", bannerSub = "";
    private int bannerAge = 999, bannerLen = 40;
    private boolean lastDeploying = true;

    // combat playback of the newest round
    private int handledRound;                       // last round number whose playback was started
    private boolean hasCombat;
    private int combatStart, combatEnd;
    private List<Hit> hits = List.of();
    private int[] hitT0 = new int[0];               // absolute tick at which each hit's lunge starts
    private boolean finalPlayed;

    // defeated cards: they stay on screen until their fall has been played, then fly to the graveyard pile
    private static final class Ghost {
        int lane, slot, deathAt, flyAt;
        boolean mine;
        Slot view;
    }
    private final List<Ghost> ghosts = new ArrayList<>();

    // my cards flying from the hand into their slot: [lane][slot] start tick (-1 = none) and start pose x, y, scale
    private final int[][] placeAt = new int[8][8];
    private final float[][][] placeFrom = new float[8][8][];
    private float[] deployFrom, retractFrom;

    // hand cards glide to their place in the fan: previous/current x, y, scale per hand index (null = not on screen)
    private float[][] cur = new float[0][], prev = new float[0][];
    private int[] showAt = new int[0];              // a freshly drawn card waits on the deck pile until this tick
    private boolean handInit;

    // hand interaction
    private int hoverHand = -1, selected = -1, held = -1;
    private boolean dragging;
    private double pressX, pressY, lastMx, lastMy;

    private Button endBtn, leaveBtn;

    public ArenaScreen(ArenaSyncPacket first) {
        super(Component.literal("Duel arena"));
        this.data = first;
        this.ticksLeft = first.ticksLeft();
        this.handledRound = first.round();
        for (int[][] a : flipAt) for (int[] b : a) Arrays.fill(b, -1);
        for (int[] a : placeAt) Arrays.fill(a, -1);
    }

    // =====================================================================================
    //  phases
    // =====================================================================================
    private boolean revealing() { return !cancelled && age < revealEnd; }
    private boolean combatRunning() { return !cancelled && hasCombat && age < combatEnd; }   // includes the short wait for the reveal to end
    private boolean animating() { return revealing() || combatRunning(); }
    private boolean matchOver() { return !cancelled && data.phase() == 1; }
    private boolean deploying() { return !cancelled && data.phase() == 0 && !animating(); }
    private int doneAt() { return Math.max(revealEnd, hasCombat ? combatEnd : 0) + 14; }
    /** Nothing more will happen: duel cancelled, or the match is decided and its last round has been played. */
    private boolean over() { return cancelled || (matchOver() && age >= doneAt()); }
    private boolean finished() { return over(); }

    private int phaseIndex() {
        if (revealing()) return 1;
        if (combatRunning() || matchOver()) return 2;
        return 0;
    }

    /** The turn number to show: while a turn is being revealed/fought the server already counts the next one. */
    private int dispTurn() {
        int t = data.turn();
        if (data.phase() == 0 && animating()) t--;
        return Mth.clamp(t, 1, Math.max(1, data.maxTurn()));
    }

    // =====================================================================================
    //  server updates
    // =====================================================================================
    public void update(ArenaSyncPacket p) {
        if (p.phase() == 2) {                                   // the duel was cancelled (forfeit, disconnect, timeout...)
            cancelled = true;
            cancelMsg = p.message();
            refreshButtons();
            return;
        }
        ArenaSyncPacket old = data;
        int oldMine = count(old), oldTurn = old.turn(), oldN = old.hand().size();
        boolean[] oldUsed = old.handUsed();
        boolean newRound = p.round() > handledRound;
        data = p;
        ticksLeft = p.ticksLeft();
        if (selected >= 0 && (selected >= p.hand().size() || p.handUsed()[selected])) selected = -1;
        if (!newRound) {                                        // (a round also changes the count: cards die)
            int mine = count(p);
            if (mine > oldMine) CardGfx.playClick(1.2f);
            else if (mine < oldMine) CardGfx.playClick(0.8f);
        }

        // a card of mine that just appeared on the board flies in from where it was played
        for (int l = 0; l < p.locs().size() && l < old.locs().size() && l < 8; l++) {
            Slot[] now = p.locs().get(l).mine(), was = old.locs().get(l).mine();
            for (int k = 0; k < now.length && k < was.length && k < 8; k++) {
                if (was[k].state() == 0 && now[k].state() == 2 && deployFrom != null) {
                    placeAt[l][k] = age;
                    placeFrom[l][k] = deployFrom;
                    deployFrom = null;
                }
            }
        }

        // which cards just became revealed? flip them one location after another
        int lastStart = -1;
        for (int l = 0; l < p.locs().size() && l < old.locs().size() && l < 8; l++) {
            for (int side = 0; side < 2; side++) {
                Slot[] now = side == 0 ? p.locs().get(l).mine() : p.locs().get(l).theirs();
                Slot[] was = side == 0 ? old.locs().get(l).mine() : old.locs().get(l).theirs();
                for (int k = 0; k < now.length && k < was.length && k < 8; k++) {
                    if (now[k].state() == 3 && was[k].state() != 3) {
                        int start = age + 4 + l * 8 + side * 6;
                        flipAt[l][side][k] = start;
                        lastStart = Math.max(lastStart, start);
                    }
                }
            }
        }

        // cards defeated this round are already gone from the slots: keep showing them ("ghosts") until their fall has been played
        if (newRound) {
            ghosts.clear();
            for (Death d : p.deaths()) {
                if (d.loc() < 0 || d.loc() >= 8 || d.loc() >= old.locs().size()) continue;
                Slot[] was = d.mine() ? old.locs().get(d.loc()).mine() : old.locs().get(d.loc()).theirs();
                if (d.slot() < 0 || d.slot() >= 8 || d.slot() >= was.length) continue;
                Ghost g = new Ghost();
                g.lane = d.loc();
                g.slot = d.slot();
                g.mine = d.mine();
                g.view = new Slot(3, d.stack(), d.atk(), 0, d.maxHp(), d.abilities(), d.flags(), d.rider());
                ghosts.add(g);
                if (was[d.slot()].state() != 3) {               // deployed and defeated in the same turn: it still flips over first
                    int side = d.mine() ? 0 : 1;
                    int start = age + 4 + d.loc() * 8 + side * 6;
                    flipAt[d.loc()][side][d.slot()] = start;
                    lastStart = Math.max(lastStart, start);
                }
            }
        }
        if (lastStart >= 0) revealEnd = lastStart + FLIP_T + 8;

        if (newRound) {                                         // a new combat round happened: play it after the flips
            handledRound = p.round();
            startCombat(p);
        }
        // new cards are drawn once the show is over
        syncHand(oldN, oldUsed, Math.max(age, Math.max(revealEnd, hasCombat ? combatEnd : 0)));
        if (p.turn() != oldTurn) { selected = -1; held = -1; dragging = false; }
        refreshButtons();
    }

    /**
     * Keeps the per-card hand animation state in line with the server's hand. A newly drawn card starts on your
     * deck pile and glides into the fan; a card you took back from the board glides back from its slot.
     */
    private void syncHand(int oldN, boolean[] oldUsed, int base) {
        int n = data.hand().size();
        if (cur.length != n) {
            cur = Arrays.copyOf(cur, n);
            prev = Arrays.copyOf(prev, n);
            showAt = Arrays.copyOf(showAt, n);
        }
        if (!handInit) { handInit = true; oldN = 0; oldUsed = null; }
        int order = 0;
        for (int i = 0; i < n; i++) {
            if (data.handUsed()[i]) { cur[i] = null; prev[i] = null; continue; }      // on the board: no hand pose
            if (i >= oldN) {                                    // drawn: fly in from the deck pile
                cur[i] = deckPose();
                prev[i] = cur[i].clone();
                showAt[i] = base + order++ * 8;
            } else if (oldUsed != null && i < oldUsed.length && oldUsed[i] && retractFrom != null) {   // taken back from the board
                cur[i] = retractFrom.clone();
                prev[i] = retractFrom.clone();
                showAt[i] = age;
                retractFrom = null;
            }
        }
    }

    private float[] deckPose() { return new float[]{pileX(false), pileY(true), pileScale() * 0.9f}; }

    /** Schedules the playback of the round's hits: locations one after another, hits inside a location staggered. */
    private void startCombat(ArenaSyncPacket p) {
        hits = p.hits();
        int n = p.locs().size();
        int[] atkN = new int[n], effN = new int[n];                  // lunging attacks / location effects (atkSlot -1) per location
        for (Hit h : hits) if (h.loc() >= 0 && h.loc() < n) { if (h.atkSlot() < 0) effN[h.loc()]++; else atkN[h.loc()]++; }
        combatStart = Math.max(age, revealEnd);
        int[] locStart = new int[n];
        int cur = combatStart;
        for (int l = 0; l < n; l++) { locStart[l] = cur; cur += ArenaMatch.locTicks(atkN[l], effN[l]); }
        int[] seenA = new int[n], seenE = new int[n];
        hitT0 = new int[hits.size()];
        for (int i = 0; i < hits.size(); i++) {
            Hit h = hits.get(i);
            int l = Mth.clamp(h.loc(), 0, n - 1);
            if (h.atkSlot() < 0) {                                  // effects land after the attacks of that location
                int after = atkN[l] > 0 ? (atkN[l] - 1) * ArenaMatch.HIT_STAGGER + 8 : 0;
                hitT0[i] = locStart[l] + ArenaMatch.LOC_LEAD + after + seenE[l]++ * ArenaMatch.EFFECT_STAGGER;
            } else {
                hitT0[i] = locStart[l] + ArenaMatch.LOC_LEAD + seenA[l]++ * ArenaMatch.HIT_STAGGER;
            }
        }
        hasCombat = !hits.isEmpty();                            // a round without any fight (e.g. empty board) is not shown
        combatEnd = cur + 10;

        // each defeated card falls when the hit that kills it lands, finishes its own attack, then flies to the graveyard
        for (Ghost g : ghosts) {
            g.deathAt = combatStart;
            int ownEnd = combatStart;
            boolean found = false;
            for (int i = 0; i < hits.size(); i++) {
                Hit h = hits.get(i);
                if (!found && h.tgtLoc() == g.lane && h.mine() != g.mine && h.tgtSlot() == g.slot && h.hpAfter() <= 0) { g.deathAt = hitT0[i] + IMPACT_T; found = true; }
                if (h.loc() == g.lane && h.mine() == g.mine && h.atkSlot() == g.slot) ownEnd = hitT0[i] + ArenaMatch.LUNGE_T;
            }
            g.flyAt = Math.max(g.deathAt + 5, ownEnd);
            combatEnd = Math.max(combatEnd, g.flyAt + FLY_T + 6);
        }
    }

    private Ghost ghostAt(int lane, boolean mine, int k) {
        for (Ghost g : ghosts) if (g.lane == lane && g.mine == mine && g.slot == k) return g;
        return null;
    }

    private static int count(ArenaSyncPacket d) {
        int n = 0;
        for (Loc l : d.locs()) for (Slot s : l.mine()) if (s.state() != 0) n++;
        return n;
    }

    private void finishReveal() {
        for (int[][] a : flipAt) for (int[] b : a) Arrays.fill(b, -1);
        int delta = revealEnd - age;
        revealEnd = Math.min(revealEnd, age);
        if (hasCombat && delta > 0) {                           // the fight follows right after the flips, so it moves up too
            combatStart -= delta;
            combatEnd -= delta;
            for (int i = 0; i < hitT0.length; i++) hitT0[i] -= delta;
            for (Ghost g : ghosts) { g.deathAt -= delta; g.flyAt -= delta; }
        }
    }

    private void refreshButtons() {
        if (endBtn == null) return;
        endBtn.visible = deploying();
        endBtn.active = deploying() && !data.meReady();
        endBtn.setMessage(Component.literal(data.meReady() ? "Waiting..." : "End Turn"));
        leaveBtn.setMessage(Component.literal(over() ? "Leave" : "Forfeit"));
        leaveBtn.visible = true;
    }

    // ---------- combat playback helpers ----------
    /** HP of a revealed card as it should look at time t: the HP after the round, with the hits that have not landed yet added back. */
    private int shownHp(int lane, boolean mine, int k, Slot s, float t) {
        int hp = s.hp();
        if (!hasCombat || t >= combatEnd) return hp;
        boolean any = false;
        for (int i = 0; i < hits.size(); i++) {
            Hit h = hits.get(i);
            if (h.tgtLoc() != lane || h.mine() == mine || h.tgtSlot() != k) continue;     // a hit on THIS card: the attacker is on the other side
            if (!any) { hp = h.hpBefore(); any = true; }
            if (t >= hitT0[i] + IMPACT_T) hp = h.hpAfter();
        }
        return hp;
    }

    /** 0..1..0 lunge curve: u = ticks since the lunge started / lunge length. */
    private static float lunge(float u) {
        float split = IMPACT_T / (float) ArenaMatch.LUNGE_T;
        if (u <= 0f || u >= 1f) return 0f;
        if (u < split) {
            float v = u / split;
            float windup = -0.16f * Mth.sin(Mth.clamp(v / 0.5f, 0f, 1f) * (float) Math.PI);     // step back a little before the strike
            return easeIn(v) + windup;
        }
        return 1f - easeInOut((u - split) / (1f - split));
    }

    // =====================================================================================
    //  layout
    // =====================================================================================
    private int top() { return 34; }                       // the header is a translucent overlay this tall
    private int slots() { return data.locs().isEmpty() ? 1 : data.locs().get(0).mine().length; }
    private int rows() { return (slots() + 1) / 2; }       // zones are 2 cards wide
    private int pad() { return 2; }

    private int laneX0(int i) { return i * width / 3; }
    private int laneX1(int i) { return (i + 1) * width / 3; }
    private float laneCx(int i) { return (laneX0(i) + laneX1(i)) / 2f; }

    // vertical budget: [header] enemy zone, plate, my zone [room for the hand]. The backgrounds fill the whole screen.
    private float reserve() { return height * 0.14f; }       // bottom strip the hand peeks into
    private float areaTop() { return top() + 10f; }          // room above the first row for the enemy stat pills
    private float areaBot() { return height - reserve(); }
    private float plateH() { return 30f; }

    /** Item scale of a card on the board (a card is 8x12 item units). */
    private float bs() {
        float zh = (areaBot() - areaTop() - plateH() - 2f * PLATE_GAP) / 2f;
        float byHeight = ((zh - (rows() - 1) * ROW_GAP) / rows()) / 12f;
        float byWidth = ((width / 3f - 12f - COL_GAP) / 2f) / 8f;
        return Mth.clamp(Math.min(byHeight, byWidth), 1.5f, 6f);
    }
    private float cw() { return 8f * bs(); }
    private float ch() { return 12f * bs(); }
    private float zoneH() { return rows() * ch() + (rows() - 1) * ROW_GAP; }

    private float enemyZoneTop() { return areaTop(); }
    private float mineZoneTop() { return areaBot() - zoneH(); }
    private float plateCy() { return (enemyZoneTop() + zoneH() + mineZoneTop()) / 2f; }

    /** Slot k sits in a 2-wide grid. Mine fill left->right, top->bottom; the enemy's are rotated 180 degrees (they sit across the table). */
    private float slotCx(int lane, int k, boolean mine) {
        if (slots() == 1) return laneCx(lane);
        int col = mine ? k % 2 : 1 - k % 2;
        return laneCx(lane) + (col - 0.5f) * (cw() + COL_GAP);
    }
    private float slotCy(int k, boolean mine) {
        int row = mine ? k / 2 : rows() - 1 - k / 2;
        return (mine ? mineZoneTop() : enemyZoneTop()) + ch() / 2f + row * (ch() + ROW_GAP);
    }

    private float handScale() { return Mth.clamp(bs() * 1.25f, 2.2f, 5f); }

    private List<Integer> availHand() {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < data.hand().size(); i++) if (!data.handUsed()[i]) out.add(i);
        return out;
    }

    /** x, y, item-scale of the k-th of n available hand cards (lifted when hovered or selected). */
    private void handPose(int k, int n, float lf, float[] out) {
        float hs = handScale(), cw = 8f * hs, ch = 12f * hs;
        float spacing = n <= 1 ? 0f : Math.min(cw * 0.95f, (width * 0.62f - cw) / (n - 1));
        float mid = (n - 1) / 2f;
        float t = n <= 1 ? 0f : (k - mid) / mid;
        out[0] = (width - 90f) / 2f + (k - mid) * spacing;
        out[1] = height - ch * 0.36f + t * t * ch * 0.06f - lf * ch * 0.32f;
        out[2] = hs * (1f + 0.3f * lf);
    }

    // =====================================================================================
    //  widgets
    // =====================================================================================
    @Override
    protected void init() {
        endBtn = addRenderableWidget(Button.builder(Component.literal("End Turn"), b -> {
            FrameworkNetwork.CHANNEL.sendToServer(ArenaActionPacket.endTurn());
            CardGfx.playClick(1.0f);
        }).bounds(width - 92, height - 26, 84, 20).build());
        leaveBtn = addRenderableWidget(Button.builder(Component.literal("Forfeit"), b -> {
            if (over()) onClose();                       // battle already decided (or duel cancelled): just leave
            else FrameworkNetwork.CHANNEL.sendToServer(ArenaActionPacket.forfeit());
        }).bounds(8, height - 26, 60, 18).build());
        refreshButtons();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean shouldCloseOnEsc() { return finished(); }   // mid-duel you must press Forfeit, so ESC cannot lose the match by accident

    // =====================================================================================
    //  tick
    // =====================================================================================
    @Override
    public void tick() {
        age++;
        if (shake > 0) shake--;
        if (bannerAge < 999) bannerAge++;
        if (ticksLeft > 0) ticksLeft--;                     // the server's deadline already includes the reveal + combat show

        boolean dep = deploying();
        if (dep != lastDeploying) { lastDeploying = dep; refreshButtons(); }

        // phase banner: DEPLOY (each turn) -> REVEAL -> BATTLE
        int pi = phaseIndex();
        String key = cancelled ? "END" : PHASES[pi] + (pi == 0 ? data.turn() : data.round());
        if (!key.equals(lastPhaseKey)) {
            lastPhaseKey = key;
            if (!cancelled) {
                bannerText = PHASES[pi];
                bannerSub = pi == 0 ? "Turn " + Math.min(data.turn(), data.maxTurn()) + "/" + data.maxTurn() : "";
                bannerLen = pi == 0 ? 40 : 22;
                bannerAge = 0;
                sfx(SoundEvents.UI_TOAST_IN, pi == 2 ? 0.8f : 1.2f, 0.7f);
            }
        }

        // flip sounds
        boolean flipSound = false;
        for (int[][] a : flipAt) for (int[] b : a) for (int v : b) if (v == age) flipSound = true;
        if (flipSound) sfx(SoundEvents.BOOK_PAGE_TURN, 1.1f, 0.9f);

        // hand cards glide towards their place in the fan (rendering interpolates between ticks, so it stays smooth at any fps)
        if (!handInit) syncHand(data.hand().size(), data.handUsed(), age);
        List<Integer> avail = availHand();
        hoverHand = held >= 0 ? -1 : pickHand(avail, lastMx, lastMy);
        float[] target = new float[3];
        for (int k = 0; k < avail.size(); k++) {
            int idx = avail.get(k);
            handPose(k, avail.size(), (idx == hoverHand || idx == selected) ? 1f : 0f, target);
            if (cur[idx] == null) { cur[idx] = target.clone(); prev[idx] = target.clone(); continue; }
            prev[idx] = cur[idx].clone();
            if (age < showAt[idx]) continue;                    // still waiting on the deck pile
            for (int c = 0; c < 3; c++) cur[idx][c] += (target[c] - cur[idx][c]) * 0.3f;
        }

        // hit sounds + screen shake at the moment each attack lands
        if (hasCombat && age < combatEnd) {
            for (int i = 0; i < hits.size(); i++) {
                if (age != hitT0[i] + IMPACT_T) continue;
                Hit h = hits.get(i);
                boolean kill = h.hpAfter() <= 0;
                if (h.atkSlot() < 0) {                                  // location effect: soft heal chime or a sizzle, no screen shake
                    if (h.dmg() < 0) sfx(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.3f, 0.35f);
                    else sfx(SoundEvents.GENERIC_BURN, 1.0f, 0.4f);
                    if (kill) sfx(SoundEvents.ITEM_BREAK, 0.8f, 0.8f);
                    continue;
                }
                shake = Math.max(shake, kill ? 7 : 3);
                sfx(SoundEvents.PLAYER_ATTACK_STRONG, 0.8f + 0.05f * (i % 5), 0.9f);
                if (kill) {
                    sfx(SoundEvents.ANVIL_LAND, 1.5f, 0.45f);
                    sfx(SoundEvents.ITEM_BREAK, 0.8f, 0.8f);
                }
            }
        }

        if (!finalPlayed && matchOver() && age >= doneAt()) {
            finalPlayed = true;
            sfx(data.overall() > 0 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : data.overall() < 0 ? SoundEvents.WITHER_HURT : SoundEvents.UI_BUTTON_CLICK.get(), 1f, 0.8f);
            refreshButtons();
        }
    }

    private static void sfx(SoundEvent e, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(e, pitch, volume));
    }

    // =====================================================================================
    //  hit testing & input
    // =====================================================================================
    private int pickHand(List<Integer> avail, double mx, double my) {
        int n = avail.size();
        float[] p = new float[3];
        if (hoverHand >= 0 && avail.contains(hoverHand)) {                // stay hovered while the mouse is on the lifted card
            handPose(avail.indexOf(hoverHand), n, 1f, p);
            if (Math.abs(mx - p[0]) <= 4f * p[2] && Math.abs(my - p[1]) <= 6f * p[2]) return hoverHand;
        }
        for (int k = n - 1; k >= 0; k--) {
            int idx = avail.get(k);
            if (idx >= showAt.length || age < showAt[idx]) continue;      // not drawn yet
            handPose(k, n, idx == selected ? 1f : 0f, p);
            if (Math.abs(mx - p[0]) <= 4f * p[2] && Math.abs(my - p[1]) <= 6f * p[2]) return idx;
        }
        return -1;
    }

    /** One card slot (used for tooltips and for taking a pending card back). */
    private boolean inSlot(double mx, double my, int lane, int k, boolean mine) {
        return Math.abs(mx - slotCx(lane, k, mine)) <= cw() / 2f + pad() && Math.abs(my - slotCy(k, mine)) <= ch() / 2f + pad();
    }

    /** The whole 2x2 zone of one side of a location: dropping a card anywhere in this band of the lane deploys it into the first free slot. */
    private boolean inZone(double mx, double my, int lane, boolean mine) {
        float y0 = (mine ? mineZoneTop() : enemyZoneTop()) - 4f;
        return mx >= laneX0(lane) + 2 && mx <= laneX1(lane) - 2 && my >= y0 && my <= y0 + zoneH() + 8f;
    }

    private int myZoneAt(double mx, double my) {
        for (int l = 0; l < data.locs().size(); l++) if (inZone(mx, my, l, true)) return l;
        return -1;
    }

    private boolean canDeployTo(int lane, int handIdx) {
        if (!deploying() || data.meReady() || handIdx < 0 || handIdx >= data.hand().size()) return false;
        if (clientCost(data.hand().get(handIdx)) > data.energy()) return false;
        int living = 0;
        for (Slot s : data.locs().get(lane).mine()) if (s.state() == 2 || (s.state() == 3 && s.hp() > 0)) living++;
        return living < laneCap(lane);
    }

    /** Value of a passive on a revealed living unit, or -1 if it has none. */
    private int passiveValue(Slot s, String name, int dflt) {
        if (s.state() != 3 || s.hp() <= 0) return -1;
        for (String id : s.abilities()) {
            AbilityDef a = FrameworkData.CLIENT.ability(FrameworkData.abilityId(id));
            if (a != null && a.timing == AbilityDef.Timing.PASSIVE && name.equals(a.passive)) return a.value > 0 ? a.value : dflt;
        }
        return -1;
    }

    /** Units one side may have here: 4, or the smallest Contain limit among the revealed living units at this location. */
    private int laneCap(int lane) {
        int cap = Math.min(ArenaMatch.SLOTS, data.locs().get(lane).slots());        // the location may lock slots (Cave); Contain lowers it further
        for (Slot[] row : new Slot[][]{data.locs().get(lane).mine(), data.locs().get(lane).theirs()})
            for (Slot s : row) {
                int v = passiveValue(s, "contain", 2);
                if (v >= 0) cap = Math.min(cap, v);
            }
        return cap;
    }

    private boolean canPlayAnything() {
        for (int i = 0; i < data.hand().size(); i++)
            if (!data.handUsed()[i] && clientCost(data.hand().get(i)) <= data.energy()) return true;
        return false;
    }

    /** Can this hand card ride the Mount in this slot? (own revealed living Mount, no rider yet, card is not a Mount itself, affordable) */
    private boolean isMountSlot(Slot s, int handIdx) {
        if (handIdx < 0 || handIdx >= data.hand().size() || s.state() != 3 || s.hp() <= 0) return false;
        if ((s.flags() & (ArenaMatch.F_MOUNTED | ArenaMatch.F_RIDER_PENDING)) != 0 || passiveValue(s, "mount", 0) < 0) return false;
        CardProfile pr = CardProfiles.clientProfile(data.hand().get(handIdx));
        if (pr.cost() > data.energy()) return false;
        for (AbilityDef a : pr.abilities()) if (a.timing == AbilityDef.Timing.PASSIVE && "mount".equals(a.passive)) return false;
        return true;
    }

    /** If the pointer is over one of my Mounts that this card can ride: {lane, slot}. */
    private int[] mountTarget(double mx, double my, int handIdx) {
        if (!deploying() || data.meReady() || handIdx < 0) return null;
        for (int l = 0; l < data.locs().size(); l++) {
            Slot[] mine = data.locs().get(l).mine();
            for (int k = 0; k < mine.length; k++) if (isMountSlot(mine[k], handIdx) && inSlot(mx, my, l, k, true)) return new int[]{l, k};
        }
        return null;
    }

    private void deploy(int handIdx, int lane) {
        if (dragging && held == handIdx) deployFrom = new float[]{(float) lastMx, (float) lastMy, handScale() * 1.1f};
        else if (handIdx >= 0 && handIdx < cur.length && cur[handIdx] != null) deployFrom = cur[handIdx].clone();
        FrameworkNetwork.CHANNEL.sendToServer(ArenaActionPacket.deploy(handIdx, lane, -1));     // -1 = server picks the first free slot
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (combatRunning()) { finishReveal(); combatEnd = Math.min(combatEnd, age); ghosts.clear(); return true; }   // click skips the combat show
        if (revealing()) { finishReveal(); return true; }
        if (button != 0 || !deploying() || data.meReady()) return false;

        for (int l = 0; l < data.locs().size(); l++) {                          // pending card of mine: take it back
            Slot[] mine = data.locs().get(l).mine();
            for (int k = 0; k < mine.length; k++) {
                if ((mine[k].state() == 2 || (mine[k].state() == 3 && (mine[k].flags() & ArenaMatch.F_RIDER_PENDING) != 0)) && inSlot(mx, my, l, k, true)) {
                    retractFrom = new float[]{slotCx(l, k, true), slotCy(k, true), bs()};
                    FrameworkNetwork.CHANNEL.sendToServer(ArenaActionPacket.retract(l, k));
                    return true;
                }
            }
        }
        int lane = myZoneAt(mx, my);
        if (selected >= 0) {                                                    // click-to-place: onto a zone, or onto one of my Mounts
            int[] mt = mountTarget(mx, my, selected);
            if (mt != null) {
                FrameworkNetwork.CHANNEL.sendToServer(ArenaActionPacket.deploy(selected, mt[0], mt[1]));
                selected = -1;
                return true;
            }
            if (lane >= 0 && canDeployTo(lane, selected)) {
                deploy(selected, lane);
                selected = -1;
                return true;
            }
        }
        int h = pickHand(availHand(), mx, my);
        if (h >= 0) { held = h; dragging = false; pressX = mx; pressY = my; return true; }
        selected = -1;
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (held >= 0 && (dragging || Math.abs(mx - pressX) + Math.abs(my - pressY) > 6)) { dragging = true; return true; }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (held >= 0 && button == 0) {
            if (dragging) {
                int lane = myZoneAt(mx, my);
                int[] mt = mountTarget(mx, my, held);
                if (mt != null) { FrameworkNetwork.CHANNEL.sendToServer(ArenaActionPacket.deploy(held, mt[0], mt[1])); selected = -1; }
                else if (lane >= 0 && canDeployTo(lane, held)) { deploy(held, lane); selected = -1; }
            } else {
                selected = selected == held ? -1 : held;                      // plain click: select / deselect
                CardGfx.playClick(1.3f);
            }
            held = -1;
            dragging = false;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    // =====================================================================================
    //  render
    // =====================================================================================
    @Override
    public void render(GuiGraphics gg, int mx, int my, float pt) {
        lastMx = mx;
        lastMy = my;
        if (!handInit) syncHand(data.hand().size(), data.handUsed(), age);
        PoseStack pose = gg.pose();
        float time = age + pt;
        pose.pushPose();
        if (shake > 0) pose.translate((Math.random() - 0.5) * shake * 0.8, (Math.random() - 0.5) * shake * 0.8, 0);

        gg.fill(0, 0, width, height, 0xFF14110E);
        int n = data.locs().size();
        for (int l = 0; l < n; l++) drawLane(gg, l, time);
        drawPillars(gg);
        drawHeader(gg);

        // locations: plate, zones, cards
        List<Component> tip = null;
        for (int l = 0; l < n; l++) {
            List<Component> t = drawLocation(gg, l, mx, my, pt, time);
            if (t != null) tip = t;
        }

        List<Component> pileTip = drawPiles(gg, mx, my, time);
        if (pileTip != null && tip == null) tip = pileTip;

        if (!over()) drawHand(gg, mx, my, time);

        if (matchOver() && over()) drawFinal(gg, time);
        if (cancelled) drawCancelled(gg);
        drawBanner(gg, pt);

        super.render(gg, mx, my, pt);
        pose.popPose();

        if (tip != null && held < 0) gg.renderComponentTooltip(font, tip, mx, my);
    }

    // ---------- backgrounds ----------
    /** Each location draws its own animated scene (see {@link ArenaScenes}); nothing is a fixed image. */
    private void drawLane(GuiGraphics gg, int lane, float time) {
        Loc loc = data.locs().get(lane);
        LocationScenes.draw(gg, loc.id(), loc.theme(), laneX0(lane), 0, laneX1(lane), height, time, lane * 7919L + loc.id().hashCode() * 104729L);
    }

    private static final ResourceLocation OAK_LOG = new ResourceLocation("minecraft", "textures/block/oak_log.png");
    private static final ResourceLocation OAK_PLANKS = new ResourceLocation("minecraft", "textures/block/oak_planks.png");
    private static final ResourceLocation DARK_PLANKS = new ResourceLocation("minecraft", "textures/block/dark_oak_planks.png");

    /** Oak log pillars between the locations (and a soft shadow on each side). */
    private void drawPillars(GuiGraphics gg) {
        for (int i = 0; i < data.locs().size() - 1; i++) {
            int x = laneX1(i);
            for (int y = 0; y < height; y += 16) {
                int h = Math.min(16, height - y);
                gg.blit(OAK_LOG, x - 4, y, 8, h, 4f, 0f, 8, h, 16, 16);
            }
            gg.fill(x - 4, 0, x - 3, height, 0x6E000000);
            gg.fill(x + 3, 0, x + 4, height, 0x6E000000);
            gg.fill(x + 4, 0, x + 7, height, 0x32000000);
            gg.fill(x - 7, 0, x - 4, height, 0x32000000);
        }
    }

    private static void tiled(GuiGraphics gg, ResourceLocation tex, int x0, int y0, int x1, int y1, int ts) {
        for (int ty = y0; ty < y1; ty += ts) {
            for (int tx = x0; tx < x1; tx += ts) {
                int w = Math.min(ts, x1 - tx), h = Math.min(ts, y1 - ty);
                int uw = w * 16 / ts, vh = h * 16 / ts;
                if (uw > 0 && vh > 0) gg.blit(tex, tx, ty, w, h, 0f, 0f, uw, vh, 16, 16);
            }
        }
    }

    // ---------- small drawing helpers: outlined text, pixel icons, vanilla-style buttons ----------
    /** Text with a 1px outline. {@code x} is the centre when {@code center} is set, otherwise the left edge; {@code y} is the top. */
    private void otext(GuiGraphics gg, String txt, float x, float y, float sc, int rgb, int outlineRgb, boolean center) {
        PoseStack ps = gg.pose();
        ps.pushPose();
        ps.translate(x, y, 0);
        ps.scale(sc, sc, 1f);
        int xo = center ? -font.width(txt) / 2 : 0;
        int oc = 0xFF000000 | outlineRgb;
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                if (dx != 0 || dy != 0) gg.drawString(font, txt, xo + dx, dy, oc, false);
        ps.translate(0, 0, 0.03f);
        gg.drawString(font, txt, xo, 0, 0xFF000000 | rgb, false);
        ps.popPose();
    }

    private static final String[] HEART = {"0110110", "1111111", "1111111", "0111110", "0011100", "0001000"};
    private static final String[] SWORD = {"0000011", "0000111", "0001110", "1011100", "0111000", "0110000", "1000000"};

    /** Draws a 7-wide pixel icon (1 = filled) with a black outline, as horizontal runs. */
    private static void icon(GuiGraphics gg, String[] rows, int x, int y, int rgb) {
        for (int pass = 0; pass < 2; pass++) {
            for (int r = 0; r < rows.length; r++) {
                String row = rows[r];
                int c = 0;
                while (c < row.length()) {
                    if (row.charAt(c) != '1') { c++; continue; }
                    int c0 = c;
                    while (c < row.length() && row.charAt(c) == '1') c++;
                    if (pass == 0) gg.fill(x + c0 - 1, y + r - 1, x + c + 1, y + r + 2, 0xFF000000);
                    else gg.fill(x + c0, y + r, x + c, y + r + 1, 0xFF000000 | rgb);
                }
            }
        }
    }

    private static void heartIcon(GuiGraphics gg, int x, int y, int rgb) {
        icon(gg, HEART, x, y, rgb);
        gg.fill(x + 1, y + 1, x + 2, y + 2, 0xFFFFB0B0);
    }

    private static void swordIcon(GuiGraphics gg, int x, int y) {
        icon(gg, SWORD, x, y, 0xE1E1EB);
        gg.fill(x, y + 6, x + 1, y + 7, 0xFF78461E);
        gg.fill(x + 1, y + 5, x + 2, y + 6, 0xFF78461E);
        gg.fill(x + 2, y + 4, x + 3, y + 5, 0xFFBE963C);
    }

    /** Vanilla-looking button face (bevelled grey, or green when {@code active}). */
    private void mcButton(GuiGraphics gg, int x0, int y0, int x1, int y1, String label, boolean active) {
        int face = active ? 0xFF568042 : 0xFF6E6E6E, hi = active ? 0xFF96C878 : 0xFFBEBEBE, lo = active ? 0xFF325028 : 0xFF3C3C3C;
        gg.fill(x0, y0, x1, y1, 0xFF000000);
        gg.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, face);
        gg.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, hi);
        gg.fill(x0 + 1, y0 + 1, x0 + 2, y1 - 1, hi);
        gg.fill(x0 + 1, y1 - 2, x1 - 1, y1 - 1, lo);
        gg.fill(x1 - 2, y0 + 1, x1 - 1, y1 - 1, lo);
        gg.drawString(font, label, (x0 + x1 - font.width(label)) / 2, y0 + (y1 - y0 - 8) / 2 + 1, active ? 0xFFFFFFFF : 0xFFBBBBBB, true);
    }

    // ---------- header: dark-oak bar, turn, timer, phase tabs, hint ----------
    private void drawHeader(GuiGraphics gg) {
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(0, 0, 300);
        tiled(gg, DARK_PLANKS, 0, 0, width, top(), 16);
        gg.fill(0, 0, width, top(), 0x46000000);
        gg.fill(0, top() - 2, width, top() - 1, 0xFF140C04);
        gg.fill(0, top() - 1, width, top(), 0xA0000000);
        otext(gg, "Turn " + dispTurn() + "/" + data.maxTurn(), 8, 4, 1.3f, GOLD, 0x000000, false);
        otext(gg, "Duel vs " + data.opponent(), width / 2f, 3, 1.3f, 0xFFFFFF, 0x000000, true);
        if (deploying()) {
            int secs = (ticksLeft + 19) / 20;
            String tm = String.format("%d:%02d", secs / 60, secs % 60);
            otext(gg, tm, width - 8 - font.width(tm) * 1.3f, 4, 1.3f, secs <= 10 ? 0xFF5555 : 0xFFFFFF, 0x000000, false);
        }

        String ver = "Arena " + Cardbound.versionLabel();                         // small and dim, right side under the timer
        otext(gg, ver, width - 8 - font.width(ver) * 0.7f, 20, 0.7f, 0xBBBBBB, 0x000000, false);

        // phase tabs: DEPLOY > REVEAL > BATTLE, the current one green
        int bw = 56, bg = 4, tabsW = bw * PHASES.length + bg * (PHASES.length - 1);
        int x = (width - tabsW) / 2, cur = cancelled ? -1 : phaseIndex();
        for (int i = 0; i < PHASES.length; i++) {
            mcButton(gg, x + i * (bw + bg), 15, x + i * (bw + bg) + bw, 29, PHASES[i], i == cur);
        }

        String hint;
        if (cancelled) hint = "Duel ended";
        else if (revealing()) hint = "Cards are revealed... (click to skip)";
        else if (combatRunning()) hint = "Battle! Every card hits an enemy card (click to skip)";
        else if (matchOver()) hint = "Battle over";
        else if (data.meReady()) hint = data.oppReady() ? "Revealing..." : "Waiting for " + data.opponent() + "...";
        else if (canPlayAnything()) hint = "Energy " + data.energy() + "/" + data.energyMax()
                + ": drag cards onto your zones (or onto a Mount), or click a card, then the zone";
        else hint = "Energy " + data.energy() + "/" + data.energyMax() + ": nothing more to play. End your turn."
                + (data.oppReady() ? " (" + data.opponent() + " is ready)" : "");
        float avail = (width - tabsW) / 2f - 16f;                       // the hint lives left of the tabs
        float hs = Math.min(1.0f, avail / Math.max(1, font.width(hint)));
        if (hs >= 0.45f) otext(gg, hint, 8, 20, hs, 0xEEEEEE, 0x000000, false);
        else otext(gg, hint, width / 2f, top() + 2, Math.min(1f, (width - 16f) / Math.max(1, font.width(hint))), 0xEEEEEE, 0x000000, true);
        pose.popPose();
    }

    private void drawBanner(GuiGraphics gg, float pt) {
        if (bannerAge >= bannerLen || bannerText.isEmpty()) return;
        float t = bannerAge + pt;
        float fadeFrom = bannerLen - 12f;
        int alpha = t < fadeFrom ? 255 : (int) (255 * Math.max(0f, 1f - (t - fadeFrom) / 12f));
        if (alpha < 8) return;
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(0, 0, 390);
        int cy = (int) plateCy();
        gg.fill(0, cy - 22, width, cy + 22, CardGfx.withAlpha(0x000000, alpha * 140 / 255));
        float pop = 1f + 0.25f * Math.max(0f, 1f - t / 8f);
        pose.pushPose();
        pose.translate(width / 2f, cy - (bannerSub.isEmpty() ? 4f : 10f) * 1f, 0);
        pose.scale(3f * pop, 3f * pop, 1f);
        int color = bannerText.equals("BATTLE") ? 0xFF8844 : bannerText.equals("REVEAL") ? 0x55CCFF : 0xFFD24D;
        gg.drawCenteredString(font, bannerText, 0, -4, CardGfx.withAlpha(color, alpha));
        pose.popPose();
        if (!bannerSub.isEmpty()) gg.drawCenteredString(font, bannerSub, width / 2, cy + 10, CardGfx.withAlpha(0xFFFFFF, alpha));
        pose.popPose();
    }

    // ---------- one location ----------
    private static boolean hasState(Slot[] slots, int state) {
        for (Slot s : slots) if (s.state() == state) return true;
        return false;
    }

    /** Draws plate, zones, cards and combat effects of one location. Returns tooltip lines if a card/plate is hovered. */
    private List<Component> drawLocation(GuiGraphics gg, int lane, int mx, int my, float pt, float time) {
        Loc loc = data.locs().get(lane);
        PoseStack pose = gg.pose();
        float cw = cw(), ch = ch(), bs = bs();
        int pad = pad();
        List<Component> tip = null;

        boolean ended = over() && matchOver();
        Result res = ended && lane < data.results().size() ? data.results().get(lane) : null;
        boolean resolved = res != null;
        int outcome = res == null ? 0 : res.outcome();
        boolean fx = hasCombat && time < combatEnd;               // combat playback is running (or about to)

        // HP this side holds at the location right now (defeated cards count 0; my pending cards count their full HP)
        int theirP = 0, myP = 0;
        for (int k = 0; k < loc.theirs().length; k++) {
            Slot s = loc.theirs()[k];
            if (s.state() == 3) theirP += Math.max(0, shownHp(lane, false, k, s, time));
        }
        for (int k = 0; k < loc.mine().length; k++) {
            Slot s = loc.mine()[k];
            if (s.state() == 3) myP += Math.max(0, shownHp(lane, true, k, s, time));
            else if (s.state() == 2) myP += clientHealth(s.stack());
        }
        boolean myPending = hasState(loc.mine(), 2);

        // name plate: an oak sign with their HP (red, left) and your HP (blue, right) held at this location
        float laneW = laneX1(lane) - laneX0(lane);
        int px0 = (int) (laneCx(lane) - laneW * 0.46f), px1 = (int) (laneCx(lane) + laneW * 0.46f);
        int py0 = (int) (plateCy() - plateH() / 2f), py1 = (int) (plateCy() + plateH() / 2f);
        pose.pushPose();
        pose.translate(0, 0, 20);
        gg.fill(px0 + 2, py0 + 3, px1 + 2, py1 + 3, 0x5A000000);
        gg.fill(px0 - 1, py0 - 1, px1 + 1, py1 + 1, 0xFF261808);
        tiled(gg, OAK_PLANKS, px0, py0, px1, py1, 16);
        if (resolved) gg.fill(px0, py0, px1, py1, outcome > 0 ? 0x4455FF55 : outcome < 0 ? 0x44FF5555 : 0x22FFFFFF);
        gg.fill(px0, py0, px1, py0 + 1, 0xFFCDAA70);
        gg.fill(px0, py0, px0 + 1, py1, 0xFFCDAA70);
        gg.fill(px0, py1 - 1, px1, py1, 0xFF70542E);
        gg.fill(px1 - 1, py0, px1, py1, 0xFF70542E);
        int boxW = 36;
        hpBox(gg, px0 + 3, py0 + 3, px0 + 3 + boxW, py1 - 3, 0xB03030, theirP, resolved && outcome < 0);
        hpBox(gg, px1 - 3 - boxW, py0 + 3, px1 - 3, py1 - 3, myPending ? 0xB0902A : 0x2E7DD0, myP, resolved && outcome > 0);
        pose.popPose();

        pose.pushPose();
        pose.translate(0, 0, 300);
        float availName = (px1 - px0) - 2f * (boxW + 10);
        float nameSc = Math.min(resolved ? 1.1f : 1.3f, availName / Math.max(1, font.width(loc.name())));
        boolean hasAbility = !loc.ability().isEmpty();
        float nameY = resolved ? plateCy() - 9f : hasAbility ? plateCy() - 11f : plateCy() - 4f * nameSc;
        otext(gg, loc.name(), laneCx(lane), nameY, hasAbility && !resolved ? Math.min(nameSc, 1.1f) : nameSc, 0xFFF4D6, 0x341F0A, true);
        if (hasAbility && !resolved) {                         // the ability's short title under the name
            float abSc = Math.min(0.72f, availName / Math.max(1, font.width(loc.ability())));
            otext(gg, loc.ability(), laneCx(lane), plateCy() + 3f, abSc, 0xFFD98A, 0x341F0A, true);
        }
        if (resolved) {                                        // result under the name, inside the plate
            String label = outcome > 0 ? "YOU HOLD IT" : outcome < 0 ? "THEY HOLD IT" : "TIE";
            otext(gg, label, laneCx(lane), plateCy() + 1f, 0.85f, outcome > 0 ? 0x66FF66 : outcome < 0 ? 0xFF6666 : 0xDDDDDD, 0x341F0A, true);
        }
        pose.popPose();
        if (mx >= px0 && mx <= px1 && my >= py0 && my <= py1) {
            tip = new ArrayList<>();
            tip.add(Component.literal(loc.name()).withStyle(s -> s.withBold(true)));
            tip.add(Component.literal(loc.desc()));
            if (loc.ability().isEmpty()) tip.add(Component.literal("No special ability").withStyle(s -> s.withColor(0x888888)));
            else {
                tip.add(Component.literal("Ability: " + loc.ability()).withStyle(s -> s.withColor(0xFFAA33).withBold(true)));
                for (String line : wrap(loc.abilityText(), 40)) tip.add(Component.literal(line).withStyle(s -> s.withColor(0xFFE0A0)));
            }
            tip.add(Component.literal("HP held here: you " + myP + ", them " + theirP).withStyle(s -> s.withColor(GOLD)));
        }

        // highlight my zone while a card is picked up and can be dropped here
        int pick = held >= 0 ? held : selected;
        if (pick >= 0 && canDeployTo(lane, pick)) {
            int zx0 = laneX0(lane) + 4, zx1 = laneX1(lane) - 4;
            int zy0 = (int) (mineZoneTop() - 4f), zy1 = (int) (mineZoneTop() + zoneH() + 4f);
            boolean over = inZone(mx, my, lane, true);
            pose.pushPose();
            pose.translate(0, 0, 12);
            if (over) gg.fill(zx0, zy0, zx1, zy1, 0x2855FF55);
            border(gg, zx0, zy0, zx1, zy1, over ? 0xFFB6FFB6 : CardGfx.withAlpha(0x55FF55, 120 + (int) (70 * Math.sin(time * 0.3f))));
            pose.popPose();
        }
        if (pick >= 0 && pick < data.hand().size()) {                           // my Mounts this card could ride
            Slot[] row = data.locs().get(lane).mine();
            for (int k = 0; k < row.length; k++) {
                if (!isMountSlot(row[k], pick)) continue;
                int bx = (int) (slotCx(lane, k, true) - cw / 2f) - 2, by = (int) (slotCy(k, true) - ch / 2f) - 2;
                pose.pushPose();
                pose.translate(0, 0, 14);
                border(gg, bx, by, bx + (int) cw + 4, by + (int) ch + 4,
                        inSlot(mx, my, lane, k, true) ? 0xFFB6FFB6 : CardGfx.withAlpha(0x55FF55, 150 + (int) (70 * Math.sin(time * 0.3f))));
                pose.popPose();
            }
        }

        // zones: (almost invisible) slot frames + cards
        for (int side = 0; side < 2; side++) {
            boolean mine = side == 0;
            Slot[] slots = mine ? loc.mine() : loc.theirs();
            for (int k = 0; k < slots.length; k++) {
                float homeX = slotCx(lane, k, mine);
                float homeY = slotCy(k, mine);
                Slot s = slots[k];
                Ghost ghost = null;
                if (s.state() == 0) {                           // a card defeated this round stays until it has fallen and flown to the graveyard
                    Ghost g = ghostAt(lane, mine, k);
                    if (g != null && time < g.flyAt + FLY_T) { ghost = g; s = g.view; }
                }

                boolean locked = k >= loc.slots();               // e.g. the Cave only has 2 usable slots per side
                // frame: stays at the home position, barely there so the background shows through
                int fx0 = (int) (homeX - cw / 2f - pad), fx1 = (int) (homeX + cw / 2f + pad), fy0 = (int) (homeY - ch / 2f - pad), fy1 = (int) (homeY + ch / 2f + pad);
                pose.pushPose();
                pose.translate(0, 0, 10);
                gg.fill(fx0, fy0, fx1, fy1, locked ? 0xB0101010 : 0x5F8B8B8B);   // inventory-slot look: dark top/left, light bottom/right
                gg.fill(fx0, fy0, fx1, fy0 + 1, 0xC8282828);
                gg.fill(fx0, fy0, fx0 + 1, fy1, 0xC8282828);
                gg.fill(fx0, fy1 - 1, fx1, fy1, 0x96FFFFFF);
                gg.fill(fx1 - 1, fy0, fx1, fy1, 0x96FFFFFF);
                if (locked) gg.drawCenteredString(font, "x", (int) homeX, (int) homeY - 4, 0xFF555555);
                pose.popPose();
                if (locked) continue;
                if (s.state() == 0) continue;

                // combat: this card lunges at its target / recoils when it is hit
                float sx = homeX, y = homeY;
                boolean lunging = false, hitsLater = false;     // hitsLater: its own attack of this round has not finished yet
                if (fx) {
                    for (int i = 0; i < hits.size(); i++) {
                        Hit h = hits.get(i);
                        if (h.loc() == lane && h.mine() == mine && h.atkSlot() == k) {
                            if (time < hitT0[i] + ArenaMatch.LUNGE_T) hitsLater = true;
                            float amt = lunge((time - hitT0[i]) / ArenaMatch.LUNGE_T);
                            if (amt != 0f) {
                                float tx = slotCx(h.tgtLoc(), h.tgtSlot(), !mine), ty = slotCy(h.tgtSlot(), !mine);
                                sx += (tx - homeX) * 0.78f * amt;
                                y += (ty - homeY) * 0.78f * amt;
                                lunging = true;
                            }
                        } else if (h.tgtLoc() == lane && h.mine() != mine && h.tgtSlot() == k && h.atkSlot() >= 0) {
                            float v = (time - (hitT0[i] + IMPACT_T)) / 14f;
                            if (v >= 0f && v < 1f) {                    // knocked back away from the attacker, then springs back
                                float dx = homeX - slotCx(h.loc(), h.atkSlot(), h.mine()), dy = homeY - slotCy(h.atkSlot(), h.mine());
                                float len = Math.max(1f, Mth.sqrt(dx * dx + dy * dy));
                                float kb = Mth.sin(v * (float) Math.PI) * (1f - v) * 8f;
                                sx += dx / len * kb;
                                y += dy / len * kb;
                            }
                        }
                    }
                }

                // defeated card: after its fall it flies to the graveyard pile
                boolean flying = false;
                float flyE = 0f;
                if (ghost != null && time >= ghost.flyAt) {
                    float u = Mth.clamp((time - ghost.flyAt) / FLY_T, 0f, 1f);
                    flyE = u * u * (3f - 2f * u);
                    sx = Mth.lerp(flyE, sx, pileX(true));
                    y = Mth.lerp(flyE, y, pileY(mine));
                    flying = true;
                }
                // my card that was just played: flies from the hand to its slot
                boolean placing = false;
                float placeE = 0f;
                float[] pf = null;
                if (mine && s.state() == 2 && lane < 8 && k < 8 && placeAt[lane][k] >= 0 && placeFrom[lane][k] != null) {
                    float u = Mth.clamp((time - placeAt[lane][k]) / PLACE_T, 0f, 1f);
                    if (u < 1f) {
                        placeE = 1f - (1f - u) * (1f - u) * (1f - u);
                        pf = placeFrom[lane][k];
                        sx = Mth.lerp(placeE, pf[0], sx);
                        y = Mth.lerp(placeE, pf[1], y);
                        placing = true;
                    }
                }

                // reveal flip
                int fa = k < 8 && lane < 8 ? flipAt[lane][side][k] : -1;
                float fp = fa < 0 ? 1f : Mth.clamp((age + pt - fa) / FLIP_T, 0f, 1f);
                boolean flipping = fa >= 0 && fp < 1f;
                boolean faceDown = s.state() == 1 || (!mine && flipping && fp < 0.5f);
                float sxs = (!mine && flipping) ? Math.max(0.03f, Math.abs(Mth.cos(fp * (float) Math.PI))) : 1f;
                float pop = flipping ? 1f + 0.12f * Mth.sin(fp * (float) Math.PI) : 1f;

                // stats as they look right now
                boolean revealed = s.state() == 3;
                int atk = revealed ? s.atk() : clientAttack(s.stack());
                int maxHp = revealed ? s.maxHp() : clientHealth(s.stack());
                int hp = revealed ? shownHp(lane, mine, k, s, time) : maxHp;
                boolean dead = revealed && hp <= 0 && !hitsLater;   // a card killed this round still gets its own hit in before it falls

                float scale = dead ? bs * 0.92f : bs;
                boolean dimLoser = false;
                if (resolved && outcome != 0 && !dead) {
                    boolean won = (mine && outcome > 0) || (!mine && outcome < 0);
                    if (!won) dimLoser = true;
                    else {
                        pose.pushPose();
                        pose.translate(0, 0, 30);
                        CardGfx.glow(gg, (int) sx, (int) y, (int) (cw / 2f), (int) (ch / 2f), GOLD, time, 70);
                        pose.popPose();
                        scale = bs * 1.06f;
                    }
                }
                if (flying) scale = Mth.lerp(flyE, scale, pileScale());
                if (placing) scale = Mth.lerp(placeE, pf[2], scale);
                pose.pushPose();
                pose.translate(sx, y, (lunging || flying || placing) ? 95 : 50);
                if (!mine) pose.mulPose(Axis.ZP.rotationDegrees(180f));            // the enemy's cards sit across the table: upside down
                pose.scale(scale * pop * sxs, scale * pop, 1f);
                if (faceDown) CardBacks.draw(gg, s.stack().isEmpty() ? CardBacks.BASE : CardBacks.themeOf(s.stack()));
                else gg.renderItem(s.stack(), -8, -8);
                if (dead) gg.fill(-4, -6, 4, 6, CardGfx.withAlpha(0x000000, 185));
                else if (dimLoser) gg.fill(-4, -6, 4, 6, CardGfx.withAlpha(0x000000, 150));
                if (s.state() == 2) {                                                  // my pending card: yellow outline
                    pose.pushPose();
                    pose.translate(0, 0, 5);
                    border(gg, -4, -6, 4, 6, 0xFFFFD24D);
                    pose.popPose();
                }
                pose.popPose();

                if (!faceDown && !flipping && !flying && !placing) {
                    // defeated: big red X over the wreck
                    if (dead) {
                        pose.pushPose();
                        pose.translate(sx, y, 290);
                        float xs = Math.max(1f, bs * 0.45f);
                        pose.scale(xs, xs, 1f);
                        gg.drawCenteredString(font, "X", 0, -4, 0xFFFF4444);
                        pose.popPose();
                    }
                    // one pill (sword = attack, heart = HP) on the card's outer edge, inside the gap so it never covers a neighbour
                    statPill(gg, sx, mine ? y + ch / 2f : y - ch / 2f, mine, 300f, atk, hp, maxHp);
                    abilityTags(gg, sx, y, s);
                }

                // tooltip (only for a card that is standing still)
                if (!lunging && !flipping && !flying && !placing && !s.stack().isEmpty() && inSlot(mx, my, lane, k, mine)) {
                    tip = cardTip(s.stack(), atk, hp, maxHp, dead, s.abilities(), s.flags(), s.rider());
                    if (s.state() == 2) tip.add(Component.literal("Click to take back").withStyle(st -> st.withColor(0xFFD24D)));
                }
            }
        }

        // impact flash + floating damage numbers for the hits of this location
        if (fx) {
            for (int i = 0; i < hits.size(); i++) {
                Hit h = hits.get(i);
                if (h.tgtLoc() != lane) continue;
                float v = time - (hitT0[i] + IMPACT_T);
                if (v < 0f || v >= POP_T) continue;
                boolean tgtMine = !h.mine();
                float tx = slotCx(lane, h.tgtSlot(), tgtMine), ty = slotCy(h.tgtSlot(), tgtMine);
                boolean effect = h.atkSlot() < 0, heal = h.dmg() < 0;
                if (v < 5f) {
                    pose.pushPose();
                    pose.translate(0, 0, 320);
                    gg.fill((int) (tx - cw / 2f), (int) (ty - ch / 2f), (int) (tx + cw / 2f), (int) (ty + ch / 2f),
                            CardGfx.withAlpha(heal ? 0x66FF88 : effect ? 0xFF8833 : 0xFFFFFF, (int) (170 * (1f - v / 5f))));
                    pose.popPose();
                }
                float u = v / POP_T;
                int alpha = u < 0.6f ? 255 : (int) (255 * (1f - (u - 0.6f) / 0.4f));
                float sc = 1f + 0.8f * Math.max(0f, 1f - v / 5f);
                pose.pushPose();
                pose.translate(tx, ty - ch * 0.15f - v * 0.7f, 330);
                pose.scale(sc, sc, 1f);
                boolean blocked = !effect && h.dmg() <= 0;                 // a shield or similar: the hit did nothing
                String num = heal ? "+" + (-h.dmg()) : blocked ? "BLOCKED" : "-" + h.dmg();
                int numCol = heal ? 0xFF66FF66 : effect ? 0xFFFFAA33 : blocked ? 0xFFBBBBBB : h.hpAfter() <= 0 ? 0xFFFF3333 : 0xFFFF7755;
                gg.drawCenteredString(font, num, 0, -4, CardGfx.withAlpha(numCol, alpha));
                pose.popPose();
            }
        }
        return tip;
    }

    /** Sword + attack and heart + HP in one dark pill straddling the outer edge of a card. */
    private void statPill(GuiGraphics gg, float cx, float edgeY, boolean mine, float z, int atk, int hp, int maxHp) {
        String a = String.valueOf(atk), h = String.valueOf(Math.max(0, hp));
        int w = font.width(a) + font.width(h) + 27, hh = 13;
        int x0 = (int) (cx - w / 2f);
        int y0 = (int) (mine ? edgeY - 5f : edgeY + 5f - hh);
        int heartCol = hp <= 0 ? 0x777777 : hp < maxHp ? 0xEB9628 : 0xDC2828;
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(0, 0, z);
        gg.fill(x0, y0, x0 + w, y0 + hh, 0xE0000000);
        gg.fill(x0 + 1, y0 - 1, x0 + w - 1, y0, 0xE0000000);
        gg.fill(x0 + 1, y0 + hh, x0 + w - 1, y0 + hh + 1, 0xE0000000);
        swordIcon(gg, x0 + 3, y0 + 3);
        gg.drawString(font, a, x0 + 12, y0 + 3, 0xFFFFFFFF, false);
        int hx = x0 + 15 + font.width(a);
        heartIcon(gg, hx, y0 + 4, heartCol);
        gg.drawString(font, h, hx + 10, y0 + 3, 0xFFFFFFFF, false);
        pose.popPose();
    }

    /** Coloured HP box on the name sign: heart on the left, outlined number in the middle. */
    private void hpBox(GuiGraphics gg, int x0, int y0, int x1, int y1, int rgb, int value, boolean highlight) {
        gg.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, highlight ? 0xFFFFD24D : 0xFF000000);
        gg.fill(x0, y0, x1, y1, 0xFF000000 | rgb);
        int lighter = ((Math.min(255, ((rgb >> 16) & 255) + 50)) << 16) | ((Math.min(255, ((rgb >> 8) & 255) + 50)) << 8) | Math.min(255, (rgb & 255) + 50);
        int darker = ((int) (((rgb >> 16) & 255) * 0.7f) << 16) | ((int) (((rgb >> 8) & 255) * 0.7f) << 8) | (int) ((rgb & 255) * 0.7f);
        gg.fill(x0, y0, x1, y0 + 1, 0xFF000000 | lighter);
        gg.fill(x0, y1 - 1, x1, y1, 0xFF000000 | darker);
        heartIcon(gg, x0 + 5, (y0 + y1) / 2 - 3, 0xDC2828);
        otext(gg, String.valueOf(value), (x0 + 15 + x1) / 2f, (y0 + y1) / 2f - 5f, 1.3f, 0xFFFFFF, 0x000000, true);
    }

    /** Greedy word wrap for tooltip lines. */
    private static List<String> wrap(String text, int max) {
        List<String> lines = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String w : text.split(" ")) {
            if (cur.length() > 0 && cur.length() + 1 + w.length() > max) { lines.add(cur.toString()); cur.setLength(0); }
            if (cur.length() > 0) cur.append(' ');
            cur.append(w);
        }
        if (cur.length() > 0) lines.add(cur.toString());
        return lines;
    }

    private static void border(GuiGraphics gg, int x0, int y0, int x1, int y1, int c) {
        gg.fill(x0, y0, x1, y0 + 1, c);
        gg.fill(x0, y1 - 1, x1, y1, c);
        gg.fill(x0, y0, x0 + 1, y1, c);
        gg.fill(x1 - 1, y0, x1, y1, c);
    }

    private List<Component> cardTip(ItemStack st, int atk, int hp, int maxHp, boolean dead, List<String> abilityIds, int flags, ItemStack rider) {
        List<Component> tip = new ArrayList<>(st.getTooltipLines(Minecraft.getInstance().player, TooltipFlag.NORMAL));
        CardProfile pr = CardProfiles.clientProfile(st);
        tip.add(Component.literal("Cost: " + pr.cost()).withStyle(s -> s.withColor(0x66AAFF)));
        tip.add(Component.literal("Attack: " + atk).withStyle(s -> s.withColor(0xFF6655)));
        tip.add(Component.literal(dead ? "Defeated" : "Health: " + hp + "/" + maxHp).withStyle(s -> s.withColor(dead ? 0x888888 : 0x66DD66)));
        List<AbilityDef> abs = new ArrayList<>();
        if (abilityIds.isEmpty()) abs.addAll(pr.abilities());
        else for (String id : abilityIds) {
            AbilityDef def = FrameworkData.CLIENT.ability(FrameworkData.abilityId(id));
            if (def != null) abs.add(def);
        }
        for (AbilityDef a : abs) {
            tip.add(Component.literal(a.name + " (" + a.timing.label + ")").withStyle(s -> s.withColor(a.timing.color).withBold(true)));
            if (!a.description.isEmpty()) tip.add(Component.literal("  " + a.description).withStyle(s -> s.withColor(0xBBBBBB)));
        }
        if ((flags & ArenaMatch.F_SHIELD) != 0) tip.add(Component.literal("Shielded: ignores the next hit").withStyle(s -> s.withColor(0x6CB6FF)));
        if ((flags & ArenaMatch.F_BURN) != 0) tip.add(Component.literal("Burning: loses 1 health each turn").withStyle(s -> s.withColor(0xFF8844)));
        if ((flags & ArenaMatch.F_POISON) != 0) tip.add(Component.literal("Poisoned: loses 1 health each turn").withStyle(s -> s.withColor(0xAA66DD)));
        if ((flags & ArenaMatch.F_STUNNED) != 0) tip.add(Component.literal("Stunned: cannot attack this turn").withStyle(s -> s.withColor(0xFFDD55)));
        if (!rider.isEmpty()) {
            String who = rider.getHoverName().getString();
            boolean waiting = (flags & ArenaMatch.F_RIDER_PENDING) != 0;
            tip.add(Component.literal((waiting ? "Rider waiting: " : "Ridden by ") + who + (waiting ? " (click to take back)" : "")).withStyle(s -> s.withColor(0xFFD24D)));
        }
        return tip;
    }

    private static int clientCost(ItemStack st) { return CardProfiles.clientProfile(st).cost(); }
    private static int clientAttack(ItemStack st) { return CardProfiles.clientProfile(st).attack(); }
    private static int clientHealth(ItemStack st) { return CardProfiles.clientProfile(st).health(); }

    /** Tooltip for a card that is not on the board yet (hand): full stats. */
    private List<Component> cardTip(ItemStack st) {
        CardProfile pr = CardProfiles.clientProfile(st);
        return cardTip(st, pr.attack(), pr.health(), pr.health(), false, List.of(), 0, ItemStack.EMPTY);
    }

    /** Tiny coloured ability tags (RAL, SHD, ...) across the middle of a revealed card. */
    private void abilityTags(GuiGraphics gg, float cx, float cy, Slot s) {
        if (s.state() != 3 || s.hp() <= 0 || s.abilities().isEmpty()) return;
        List<AbilityDef> abs = new ArrayList<>();
        for (String id : s.abilities()) {
            AbilityDef a = FrameworkData.CLIENT.ability(FrameworkData.abilityId(id));
            if (a != null) abs.add(a);
        }
        if (abs.isEmpty()) return;
        int gap = 3, total = -gap;
        for (AbilityDef a : abs) total += font.width(a.tag) + gap;
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(cx, cy, 285f);
        pose.scale(0.55f, 0.55f, 1f);
        int x = -total / 2;
        for (AbilityDef a : abs) {
            gg.drawString(font, a.tag, x, -4, 0xFF000000 | a.timing.color, true);
            x += font.width(a.tag) + gap;
        }
        pose.popPose();
    }

    // ---------- deck + graveyard piles ----------
    private float pileScale() {
        float margin = (laneX1(0) - laneX0(0) - 2f * cw() - COL_GAP) / 2f;          // free space at the screen edge next to the first zone
        return Mth.clamp((margin - 8f) / 8f, 1.3f, Math.max(1.3f, bs() * 0.8f));
    }
    private float pileX(boolean grave) { float ps = pileScale(); return grave ? 6f + 4f * ps : width - 6f - 4f * ps; }   // graveyard left, deck right
    private float pileY(boolean mine) { float ps = pileScale(); return mine ? areaBot() - 6f * ps - 3f : areaTop() + 6f * ps + 3f; }

    private int fallingCards(boolean mine, float time) {
        int n = 0;
        for (Ghost g : ghosts) if (g.mine == mine && time < g.flyAt + FLY_T) n++;
        return n;
    }

    private List<Component> drawPiles(GuiGraphics gg, int mx, int my, float time) {
        List<Component> tip = null;
        float ps = pileScale();
        for (int side = 0; side < 2; side++) {
            boolean mine = side == 0;
            int deck = mine ? data.myDeck() : data.oppDeck();
            List<ItemStack> grave = mine ? data.myGrave() : data.oppGrave();
            int graveN = Math.max(0, grave.size() - fallingCards(mine, time));      // cards still flying there are not counted yet
            float dx = pileX(false), gx = pileX(true), y = pileY(mine);
            drawPile(gg, dx, y, ps, deck, ItemStack.EMPTY, "Deck " + deck, false);
            drawPile(gg, gx, y, ps, graveN, graveN > 0 ? grave.get(graveN - 1) : ItemStack.EMPTY, "Grave " + graveN, true);
            if (Math.abs(mx - dx) <= 4f * ps && Math.abs(my - y) <= 6f * ps) {
                tip = new ArrayList<>();
                tip.add(Component.literal(mine ? "Your deck" : "Enemy deck").withStyle(st -> st.withBold(true)));
                tip.add(Component.literal(deck + " card" + (deck == 1 ? "" : "s") + " left"));
            } else if (Math.abs(mx - gx) <= 4f * ps && Math.abs(my - y) <= 6f * ps) {
                tip = new ArrayList<>();
                tip.add(Component.literal(mine ? "Your graveyard" : "Enemy graveyard").withStyle(st -> st.withBold(true)));
                if (graveN == 0) tip.add(Component.literal("No defeated cards yet").withStyle(st -> st.withColor(0x888888)));
                for (int i = graveN - 1; i >= Math.max(0, graveN - 10); i--) tip.add(grave.get(i).getHoverName());
                if (graveN > 10) tip.add(Component.literal("... and " + (graveN - 10) + " more").withStyle(st -> st.withColor(0x888888)));
            }
        }
        return tip;
    }

    /** A stack of up to 3 layers: card backs for the deck, dimmed cards (newest on top) for the graveyard. */
    private void drawPile(GuiGraphics gg, float cx, float cy, float ps, int count, ItemStack face, String label, boolean grave) {
        PoseStack pose = gg.pose();
        if (count <= 0) {
            int x0 = (int) (cx - 4f * ps), x1 = (int) (cx + 4f * ps), y0 = (int) (cy - 6f * ps), y1 = (int) (cy + 6f * ps);
            pose.pushPose();
            pose.translate(0, 0, 30);
            gg.fill(x0, y0, x1, y1, 0x5F8B8B8B);                    // same inventory-slot look as the board slots
            gg.fill(x0, y0, x1, y0 + 1, 0xC8282828);
            gg.fill(x0, y0, x0 + 1, y1, 0xC8282828);
            gg.fill(x0, y1 - 1, x1, y1, 0x96FFFFFF);
            gg.fill(x1 - 1, y0, x1, y1, 0x96FFFFFF);
            pose.popPose();
        } else {
            int layers = Math.min(3, count);
            for (int i = layers - 1; i >= 0; i--) {
                pose.pushPose();
                pose.translate(cx - i * 1.4f, cy - i * 1.4f, 30 + (layers - i));
                pose.scale(ps, ps, 1f);
                if (grave && i == 0) {
                    gg.renderItem(face, -8, -8);
                    gg.fill(-4, -6, 4, 6, CardGfx.withAlpha(0x000000, 150));
                } else {
                    CardBacks.draw(gg, CardBacks.BASE);
                    if (grave) gg.fill(-4, -6, 4, 6, CardGfx.withAlpha(0x000000, 120));
                }
                pose.popPose();
            }
        }
        int w = font.width(label) + 8, h = 12;                      // dark pill on the bottom edge, like the card stat pills
        int lx = (int) (cx - w / 2f), ly = (int) (cy + 6f * ps - h / 2f);
        pose.pushPose();
        pose.translate(0, 0, 300);
        gg.fill(lx, ly, lx + w, ly + h, 0xE0000000);
        gg.fill(lx + 1, ly - 1, lx + w - 1, ly, 0xE0000000);
        gg.fill(lx + 1, ly + h, lx + w - 1, ly + h + 1, 0xE0000000);
        gg.drawString(font, label, lx + 4, ly + 2, grave ? 0xFFFF9C9C : 0xFF9CC8FF, false);
        pose.popPose();
    }

    // ---------- hand ----------
    private void drawHand(GuiGraphics gg, int mx, int my, float time) {
        PoseStack pose = gg.pose();
        float pt = time - age;
        List<Integer> avail = availHand();
        int n = avail.size();
        gg.fillGradient(0, (int) (height - reserve() - 10), width, height, 0x00000000, 0x99000000);   // soft shade so the hand reads over the background
        int hovered = -1;
        for (int k = 0; k < n; k++) {
            int idx = avail.get(k);
            if (idx == held && dragging) continue;
            if (idx == hoverHand || idx == selected) { if (idx == hoverHand) hovered = idx; continue; }
            float[] p = shownPose(idx, pt);
            if (p != null) drawHandCard(gg, data.hand().get(idx), p, 100 + k * 3, false, time);
        }
        for (int idx : new int[]{hoverHand, selected}) {                          // lifted cards on top
            if (idx < 0 || !avail.contains(idx) || (idx == held && dragging)) continue;
            float[] p = shownPose(idx, pt);
            if (p != null) drawHandCard(gg, data.hand().get(idx), p, 250, idx == selected, time);
        }
        if (held >= 0 && dragging) {                                              // card following the mouse
            float hs = handScale() * 1.1f;
            drawHandCard(gg, data.hand().get(held), new float[]{(float) lastMx, (float) lastMy, hs}, 350, true, time);
        }
        pose.pushPose();
        pose.translate(0, 0, 300);
        otext(gg, "Hand (" + n + ")", 8, height - 42, 1.15f, 0xEEEEEE, 0x000000, false);
        pose.popPose();

        if (hovered >= 0 && held < 0) {
            gg.renderComponentTooltip(font, cardTip(data.hand().get(hovered)), mx, my);
        }
    }

    /** The glided pose of a hand card, interpolated between the last two ticks; null while it waits to be drawn. */
    private float[] shownPose(int idx, float pt) {
        if (idx >= cur.length || cur[idx] == null || prev[idx] == null || age + pt < showAt[idx]) return null;
        float[] c = cur[idx], p = prev[idx];
        return new float[]{Mth.lerp(pt, p[0], c[0]), Mth.lerp(pt, p[1], c[1]), Mth.lerp(pt, p[2], c[2])};
    }

    private void drawHandCard(GuiGraphics gg, ItemStack st, float[] p, float z, boolean outline, float time) {
        PoseStack pose = gg.pose();
        if (outline) {
            pose.pushPose();
            pose.translate(0, 0, z - 5);
            CardGfx.glow(gg, (int) p[0], (int) p[1], (int) (4 * p[2]), (int) (6 * p[2]), CardGfx.rarityColor(st), time, 55);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(p[0], p[1], z);
        pose.scale(p[2], p[2], 1f);
        gg.renderItem(st, -8, -8);
        int cost = clientCost(st);
        boolean afford = cost <= data.energy();
        if (!afford) gg.fill(-4, -6, 4, 6, 0xA0000000);
        pose.popPose();
        pose.pushPose();                                                       // cost badge on the card's top-left corner
        pose.translate(p[0] - 4f * p[2], p[1] - 6f * p[2], z + 16f);
        int bw = (int) (1.7f * p[2]);
        gg.fill(-bw, -bw, bw, bw, afford ? 0xFF2D6BE0 : 0xFF555555);
        float ts = Math.max(0.7f, p[2] * 0.3f);
        pose.scale(ts, ts, 1f);
        gg.drawCenteredString(font, String.valueOf(cost), 0, -4, 0xFFFFFFFF);
        pose.popPose();
        int hp = clientHealth(st);
        statPill(gg, p[0], p[1] - 6f * p[2], false, z + 15f, clientAttack(st), hp, hp);   // pill straddles the top edge: the bottom of the fan is off screen
    }

    // ---------- end screens ----------
    private void drawFinal(GuiGraphics gg, float time) {
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(0, 0, 380);
        int o = data.overall();
        int y0 = height / 2 - 34, y1 = height / 2 + 34;
        gg.fill(0, y0, width, y1, 0xCC000000);
        pose.pushPose();
        pose.translate(width / 2f, height / 2f - 8, 0);
        float pulse = 1f + 0.05f * Mth.sin(time * 0.2f);
        pose.scale(4f * pulse, 4f * pulse, 1f);
        gg.drawCenteredString(font, o > 0 ? "VICTORY!" : o < 0 ? "DEFEAT" : "DRAW", 0, -4, o > 0 ? 0x55FF55 : o < 0 ? 0xFF5555 : 0xDDDDDD);
        pose.popPose();
        int mine = 0, theirs = 0;
        for (Result r : data.results()) { if (r.outcome() > 0) mine++; else if (r.outcome() < 0) theirs++; }
        gg.drawCenteredString(font, "Locations held: " + mine + " - " + theirs + "   |   Cards were not lost or gained.", width / 2, height / 2 + 14, 0xBBBBBB);
        pose.popPose();
    }

    private void drawCancelled(GuiGraphics gg) {
        PoseStack pose = gg.pose();
        pose.pushPose();
        pose.translate(0, 0, 380);
        gg.fill(0, height / 2 - 26, width, height / 2 + 26, 0xDD000000);
        gg.drawCenteredString(font, "Duel ended", width / 2, height / 2 - 14, 0xFF5555);
        gg.drawCenteredString(font, cancelMsg, width / 2, height / 2 + 2, 0xFFFFFF);
        pose.popPose();
    }

    private static float easeIn(float t) { return t * t * t; }
    private static float easeInOut(float t) { return t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f; }
}

