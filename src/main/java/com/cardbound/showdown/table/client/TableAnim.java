package com.cardbound.showdown.table.client;

import com.cardbound.showdown.core.Matchup;
import com.cardbound.showdown.core.ShowdownType;
import com.cardbound.showdown.net.CardView;
import com.cardbound.showdown.net.ShowdownRoundResultPacket;
import net.minecraft.util.Mth;

/**
 * Timelines. Selection: a played card flies in face down. Result: the server sends the whole round at once and this class
 * plays it out the way the rules read: all four cards flip together, the location is felt, then clash 1 and clash 2 are
 * worked out one after the other (matchup, location modifier, final power, who wins, VP), then the cards go to the bottom
 * of their decks. Time is in client ticks since the table was bound.
 */
public final class TableAnim {
    public static int age;

    // result timeline (ticks since the result arrived)
    public static final int FLIP_AT = 24, FLIP_LEN = 14;
    public static final int INFO_AT = 42;                       // type appears over all four cards
    public static final int CLASH_AT = 64, CLASH_LEN = 82;      // clash n starts at CLASH_AT + n * CLASH_LEN
    public static final int RETURN_AT = CLASH_AT + 2 * CLASH_LEN, RETURN_LEN = 18;
    public static final int END = RETURN_AT + RETURN_LEN + 14;
    // inside a clash
    public static final int MATCH_AT = 0, MOD_AT = 16, FINAL_AT = 30, VERDICT_AT = 46, VP_AT = 52;

    private static ShowdownRoundResultPacket res;
    private static int resultStart = -1;
    private static int openedAt = -100;

    private TableAnim() {}

    public static void reset() {
        res = null;
        resultStart = -1;
        openedAt = -100;
    }

    public static void onRoundOpened() {
        openedAt = age;
        res = null;
        resultStart = -1;
    }

    public static void startResult(ShowdownRoundResultPacket p) {
        res = p;
        resultStart = age;
    }

    public static boolean running() {
        return res != null && age - resultStart < END;
    }

    /** True while the whole round (reveal, clashes, return) is playing. */
    public static boolean animating() {
        return running();
    }

    /** 0..1 over the 14 ticks after the location was revealed (for the hologram to switch on). */
    public static float locationReveal(float time) {
        return Mth.clamp((time - openedAt) / 14f, 0f, 1f);
    }

    /** Time since the result arrived, or -1 when there is none. */
    public static float t(float time) {
        return res == null ? -1f : time - resultStart;
    }

    // =====================================================================================
    //  what each card looks like right now
    // =====================================================================================
    public static final class Visual {
        public CardView card;          // may be null for a face-down card whose identity the viewer does not know
        public float flipDeg;          // 0 = face down, 180 = face up
        public float du, dv, lift;     // offset from the slot, in blocks
        public float tilt, scale = 1f;
        public float glow;             // 0..1 gold rim
        public boolean rim;            // your own face-down card: a rim so you know which is yours
    }

    /** Slot n (0/1) of a side at the given time, or null when no card lies there. */
    public static Visual visual(boolean mine, int n, float time) {
        if (TableClient.phase == TableClient.Phase.RESULT && res != null) return resultVisual(mine, n, time);
        if (TableClient.phase != TableClient.Phase.SELECT) return null;
        Visual v = new Visual();
        float since;
        if (mine) {
            int idx = TableClient.placed[n];
            if (idx < 0 || idx >= TableClient.hand.size()) return null;
            v.card = TableClient.hand.get(idx);
            v.rim = true;
            since = time - TableClient.placedAt[n];
        } else {
            if (!TableClient.oppLocked) return null;
            since = time - TableClient.oppLockAt - n * 4;                 // the two cards land a moment apart
        }
        flyIn(v, mine, n, Mth.clamp(since / 10f, 0f, 1f));
        return v;
    }

    /** A card that was just played flies in from the player's edge of the table. */
    private static void flyIn(Visual v, boolean mine, int n, float p) {
        if (p >= 1f) return;
        float e = 1f - (1f - p) * (1f - p) * (1f - p);
        float[] home = TableGeometry.play(mine, n);
        float fromV = (mine ? -1f : 1f) * 1.0f;
        v.du = (0f - home[0]) * (1f - e);
        v.dv = (fromV - home[1]) * (1f - e);
        v.lift = Mth.sin(p * (float) Math.PI) * 0.22f + (1f - e) * 0.12f;
    }

    private static Visual resultVisual(boolean mine, int n, float time) {
        if (n >= res.clashes().size()) return null;
        ShowdownRoundResultPacket.Clash c = res.clashes().get(n);
        float t = time - resultStart;
        if (t >= RETURN_AT + RETURN_LEN) return null;
        Visual v = new Visual();
        v.card = mine ? c.mine() : c.theirs();

        // all four cards turn over together
        float fp = Mth.clamp((t - FLIP_AT) / FLIP_LEN, 0f, 1f);
        v.flipDeg = 180f * fp * fp * (3f - 2f * fp);
        v.lift = Mth.sin(fp * (float) Math.PI) * 0.07f;
        if (t < FLIP_AT) v.rim = mine;

        // the verdict of this clash
        float vt = t - (CLASH_AT + n * CLASH_LEN + VERDICT_AT);
        if (vt >= 0f) {
            float s = Mth.clamp(vt / 8f, 0f, 1f);
            s = s * s * (3f - 2f * s);
            int r = c.result();
            boolean win = mine ? r > 0 : r < 0, lose = mine ? r < 0 : r > 0;
            if (win) {
                v.lift += 0.035f * s;
                v.glow = s;
                v.scale = 1f + 0.05f * s;
                v.dv += (mine ? 1f : -1f) * 0.03f * Mth.sin(Mth.clamp(vt / 10f, 0f, 1f) * (float) Math.PI);
            } else if (lose) {
                v.tilt = (mine ? 7f : -7f) * s;
                v.scale = 1f - 0.04f * s;
            } else {
                v.glow = 0.5f * s;
            }
        }

        // afterwards both cards go to the bottom of their deck
        float rt = t - RETURN_AT;
        if (rt >= 0f) {
            float p = Mth.clamp(rt / RETURN_LEN, 0f, 1f);
            float e = p * p * (3f - 2f * p);
            float[] home = TableGeometry.play(mine, n), deck = TableGeometry.deck(mine);
            v.du += (deck[0] - home[0]) * e;
            v.dv += (deck[1] - home[1]) * e;
            v.lift += Mth.sin(p * (float) Math.PI) * 0.18f;
            v.flipDeg = 180f * (1f - e);          // turns back face down on the way
            v.scale *= 1f - 0.1f * e;
            v.glow = 0f;
            v.tilt *= 1f - e;
        }
        return v;
    }

    // =====================================================================================
    //  floating numbers over the cards (what the rules call the reveal and resolve phases)
    // =====================================================================================
    public static final class Info {
        public String typeLine = "", matchLine = "", modLine = "", finalLine = "", verdict = "";
        public ShowdownType type;
        public int typeColor = 0xFFFFFFFF, matchColor = 0xFFFFFFFF, modColor = 0xFFFFFFFF, finalColor = 0xFFFFD166, verdictColor = 0xFFFFFFFF;
    }

    /** What to float above the card in slot n of a side at this time, or null when nothing should show. */
    public static Info info(boolean mine, int n, float time) {
        if (res == null || n >= res.clashes().size()) return null;
        float t = time - resultStart;
        if (t < INFO_AT || t >= RETURN_AT) return null;
        ShowdownRoundResultPacket.Clash c = res.clashes().get(n);
        CardView card = mine ? c.mine() : c.theirs();
        Matchup mu = mine ? c.myMatchup() : c.theirMatchup();
        int mod = mine ? c.myMod() : c.theirMod();
        float ct = t - (CLASH_AT + n * CLASH_LEN);

        Info i = new Info();
        ShowdownType type = card.type();
        i.type = type;                      // shown as an icon, the name stays plain
        i.typeColor = 0xFFE8E8E8;
        i.typeLine = type.displayName();     // the card's strength is hidden: only type, matchup, location change and the verdict show
        if (ct >= MATCH_AT) {
            i.matchLine = mu == Matchup.ADVANTAGE ? "Advantage x2" : mu == Matchup.DISADVANTAGE ? "Disadvantage x0.5" : "x1";
            i.matchColor = mu == Matchup.ADVANTAGE ? 0xFF7CE07C : mu == Matchup.DISADVANTAGE ? 0xFFFF6A5A : 0xFFD0D0D0;
        }
        if (ct >= MOD_AT && mod != 0) {
            i.modLine = (mod > 0 ? "Location +" : "Location -") + Matchup.format(Math.abs(mod));
            i.modColor = mod > 0 ? 0xFF7CE07C : 0xFFFF6A5A;
        }
        if (ct >= VERDICT_AT) {
            int r = c.result();
            boolean win = mine ? r > 0 : r < 0, lose = mine ? r < 0 : r > 0;
            i.verdict = win ? "WIN" : lose ? "LOSE" : "TIE";
            i.verdictColor = win ? 0xFF7CE07C : lose ? 0xFFFF6A5A : 0xFFFFD166;
        }
        return i;
    }

    /** VP shown for a side: the score before the round plus the clashes whose VP has been awarded by now. */
    public static int vpShown(boolean mine, float time) {
        if (res == null) return mine ? TableClient.vpMine : TableClient.vpTheirs;
        int vp = mine ? res.myVpBefore() : res.theirVpBefore();
        float t = time - resultStart;
        for (int n = 0; n < res.clashes().size(); n++) {
            if (t >= CLASH_AT + n * CLASH_LEN + VP_AT) vp += mine ? res.clashes().get(n).myVp() : res.clashes().get(n).theirVp();
        }
        return vp;
    }

    /** 0..1 pulse for the location when the cards are revealed, and once more per clash it resolves. */
    public static float locationPulse(float time) {
        if (res == null) return 0f;
        float t = time - resultStart;
        float best = 0f;
        float[] starts = {INFO_AT - 4, CLASH_AT, CLASH_AT + CLASH_LEN};
        for (float s : starts) {
            float p = (t - s) / 16f;
            if (p >= 0f && p < 1f) best = Math.max(best, Mth.sin(p * (float) Math.PI));
        }
        return best;
    }

    /** Deck count shown for a side (the two cards come back at the end of the round). */
    public static int deckShown(float time) {
        float t = time - resultStart;
        return TableClient.deckCount + (res != null && t >= RETURN_AT + RETURN_LEN ? 2 : 0);
    }

    public static ShowdownRoundResultPacket result() { return res; }
}
