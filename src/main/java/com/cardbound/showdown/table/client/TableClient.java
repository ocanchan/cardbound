package com.cardbound.showdown.table.client;

import com.cardbound.showdown.client.ShowdownRevealScreen;
import com.cardbound.showdown.client.ShowdownSelectScreen;
import com.cardbound.showdown.net.CardView;
import com.cardbound.showdown.net.LocationView;
import com.cardbound.showdown.net.ModNetwork;
import com.cardbound.showdown.net.ShowdownRoundOpenPacket;
import com.cardbound.showdown.net.ShowdownRoundResultPacket;
import com.cardbound.showdown.net.ShowdownSelectPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

/** Client-side state of the Showdown match this player is playing on the table. Display state only: the server decides everything. */
public final class TableClient {
    public enum Phase { NONE, SELECT, RESULT }

    public static boolean bound, virtualOpp, finished;
    public static BlockPos mat = BlockPos.ZERO, oppMat = BlockPos.ZERO;
    public static int fx = 0, fz = 1;                       // horizontal direction toward the opponent
    public static Phase phase = Phase.NONE;

    // the round being played
    public static ShowdownRoundOpenPacket open;
    public static List<CardView> hand = List.of();
    public static final int[] placed = {-1, -1};            // hand index lying in my slot 1 / slot 2
    public static final int[] placedAt = {-1, -1};          // TableAnim.age when it was placed
    public static int oppLockAt = -1;
    public static boolean locked, oppLocked;
    public static int selected;                             // hand index picked with the scroll wheel
    public static long deadline;                            // game time at which the lineup is forced
    public static int vpMine, vpTheirs, deckCount, round, rounds;
    public static LocationView location;
    public static String opponent = "";
    public static ShowdownRoundResultPacket result;

    /** What the crosshair is over: see TableGeometry.hit. */
    public static int hover = -1;

    private static long lingerUntil;
    private static final int LINGER_TICKS = 20 * 18;

    private TableClient() {}

    public static boolean active() {
        return bound && phase != Phase.NONE;
    }

    public static boolean canSelect() {
        return bound && phase == Phase.SELECT && !locked;
    }

    // ---------- from the server ----------
    public static void onBind(boolean b, BlockPos m, BlockPos om, boolean virt, int x, int z) {
        Minecraft mc = Minecraft.getInstance();
        if (!b) {
            if (phase == Phase.RESULT && result != null && result.matchOver() && mc.level != null) {
                finished = true;                                   // leave the final board and the banner up for a while
                lingerUntil = mc.level.getGameTime() + LINGER_TICKS;
            } else {
                clear();
            }
            return;
        }
        clear();
        bound = true;
        mat = m;
        oppMat = om;
        virtualOpp = virt;
        fx = x;
        fz = z;
        if (mc.screen instanceof ShowdownSelectScreen || mc.screen instanceof ShowdownRevealScreen) mc.setScreen(null);
        TableAnim.reset();
    }

    public static void onRoundOpen(ShowdownRoundOpenPacket p) {
        Minecraft mc = Minecraft.getInstance();
        boolean sameRound = open != null && phase == Phase.SELECT && open.round() == p.round();
        open = p;
        hand = p.hand();
        if (!sameRound) TableAnim.onRoundOpened();
        placed[0] = placed[1] = -1;                                // a re-sent open means the server rejected the lineup
        placedAt[0] = placedAt[1] = -1;
        oppLockAt = -1;
        locked = false;
        oppLocked = false;
        result = null;
        phase = Phase.SELECT;
        location = p.location();
        opponent = p.opponent();
        round = p.round();
        rounds = p.rounds();
        vpMine = p.myVp();
        vpTheirs = p.theirVp();
        deckCount = p.deckCount();
        deadline = (mc.level != null ? mc.level.getGameTime() : 0) + p.seconds() * 20L;
        selected = firstUnplaced(0, 1);
    }

    public static void onOpponentLocked(boolean l) {
        if (l && !oppLocked) oppLockAt = TableAnim.age;
        oppLocked = l;
    }

    public static void onResult(ShowdownRoundResultPacket p) {
        result = p;
        phase = Phase.RESULT;
        location = p.location();
        round = p.round();
        rounds = p.rounds();
        locked = true;
        TableAnim.startResult(p);
    }

    public static void onClose(String message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && message != null && !message.isEmpty()) mc.player.displayClientMessage(Component.literal(message), false);
        clear();
    }

    public static void onAnim(UUID id, int anim) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.level.getPlayerByUUID(id) instanceof AbstractClientPlayer p) TableAnimations.play(p, anim);
    }

    // ---------- the player's own actions ----------
    /** Puts the selected hand card face down in my slot {@code slot} (0 or 1); a card already there returns to the hand. */
    public static void place(int slot) {
        if (!canSelect() || selected < 0 || selected >= hand.size()) return;
        int other = 1 - slot;
        if (placed[other] == selected) placed[other] = -1;         // moving a card between my two slots
        placed[slot] = selected;
        placedAt[slot] = TableAnim.age;
        selected = firstUnplaced(selected, 1);
    }

    /** Takes the card in my slot back into the hand. */
    public static void take(int slot) {
        if (!canSelect() || placed[slot] < 0) return;
        selected = placed[slot];
        placed[slot] = -1;
        placedAt[slot] = -1;
    }

    public static boolean lineupReady() {
        return placed[0] >= 0 && placed[1] >= 0;
    }

    /** Locks the lineup in: slot 1 first, slot 2 second, exactly as the select screen sends it. */
    public static void lock() {
        if (!canSelect() || !lineupReady()) return;
        locked = true;
        ModNetwork.CHANNEL.sendToServer(new ShowdownSelectPacket(new int[]{placed[0], placed[1]}));
    }

    public static void forfeit() {
        if (bound && phase == Phase.SELECT) ModNetwork.CHANNEL.sendToServer(new ShowdownSelectPacket(new int[0]));
    }

    public static boolean isPlaced(int handIndex) {
        return placed[0] == handIndex || placed[1] == handIndex;
    }

    /** Next hand index at or after {@code from} (stepping by dir, wrapping) that is not lying on the table, or -1. */
    public static int firstUnplaced(int from, int dir) {
        int n = hand.size();
        if (n == 0) return -1;
        int i = Math.floorMod(from, n);
        for (int t = 0; t < n; t++) {
            if (!isPlaced(i)) return i;
            i = Math.floorMod(i + dir, n);
        }
        return -1;
    }

    public static int unplacedCount() {
        int c = 0;
        for (int i = 0; i < hand.size(); i++) if (!isPlaced(i)) c++;
        return c;
    }

    public static int secondsLeft() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0;
        return (int) Math.max(0, (deadline - mc.level.getGameTime() + 19) / 20);
    }

    public static void tick(Minecraft mc) {
        TableAnim.age++;
        if (finished && mc.level != null && mc.level.getGameTime() >= lingerUntil) clear();
    }

    public static void clear() {
        bound = false;
        finished = false;
        phase = Phase.NONE;
        open = null;
        result = null;
        hand = List.of();
        placed[0] = placed[1] = -1;
        placedAt[0] = placedAt[1] = -1;
        oppLockAt = -1;
        locked = oppLocked = false;
        hover = -1;
        selected = 0;
        TableAnim.reset();
    }
}
