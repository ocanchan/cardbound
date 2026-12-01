package com.cardbound.showdown.table.client;

import com.cardbound.display.PlaymatBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything is, in table-local coordinates: u = to the viewer's right, v = toward the opponent, origin = middle of the
 * two playmat halves. Slot positions come straight from the Cardbound playmat block (PlaymatBlock.positions), so cards always
 * sit where the mat artwork has its outlines. Every client lays the table out from its own point of view.
 */
public final class TableGeometry {
    /** The outline of a play slot on the playmat artwork, in blocks (measured off playmat_lines.png). */
    public static final float SLOT_W = 0.266f, SLOT_H = 0.365f;
    /** A card sprite is 32x32 with a 16x24 card in it: the card is half the sprite wide and three quarters tall. */
    public static final float CARD_W_OF_SPRITE = 0.5f, CARD_H_OF_SPRITE = 0.75f;

    /**
     * The playmat block positions are where Cardbound draws the card ITEM (the middle of its 32x32 sprite). The card inside the
     * sprite sits a little toward the sprite's top, so the outline on the mat is that far from the sprite middle: toward the
     * opponent for my half, toward me for theirs (their half is turned around). Fraction of the sprite size; ~3 px of 32.
     * If cards still sit off their outlines, change this one number (positive = move the card toward the far end of its own half).
     */
    public static final float SPRITE_SHIFT = 0f;   // the card art is centred in its 64x64 sprite now (32x48 at 16..47 / 8..55), so the sprite middle IS the card middle

    private static List<Vec3> mineW = List.of(), oppW = List.of();
    private static Vec3 origin = Vec3.ZERO;
    private static float cardScale = 0.42f;
    private static boolean valid;

    private TableGeometry() {}

    /** Re-reads the two mats. Call once per frame / tick before using anything else. Returns false if my mat is gone. */
    public static boolean refresh(Level lv) {
        valid = false;
        BlockPos m = TableClient.mat, o = TableClient.oppMat;
        BlockState my = lv.getBlockState(m);
        if (!(my.getBlock() instanceof PlaymatBlock pb)) return false;
        BlockState opp = lv.getBlockState(o);
        BlockState oppUse = opp.getBlock() instanceof PlaymatBlock
                ? opp
                : my.setValue(PlaymatBlock.FACING, my.getValue(PlaymatBlock.FACING).getOpposite());   // practice bot: where its half would be
        mineW = world(pb.positions(my), m);
        oppW = world(((PlaymatBlock) oppUse.getBlock()).positions(oppUse), o);
        cardScale = pb.cardScale();
        origin = new Vec3((m.getX() + o.getX()) / 2.0 + 0.5, mineW.get(0).y, (m.getZ() + o.getZ()) / 2.0 + 0.5);
        valid = true;
        return true;
    }

    private static List<Vec3> world(List<Vec3> local, BlockPos p) {
        List<Vec3> out = new ArrayList<>(local.size());
        for (Vec3 v : local) out.add(v.add(p.getX(), p.getY(), p.getZ()));
        return out;
    }

    public static boolean valid() { return valid; }

    public static Vec3 origin() { return origin; }

    /** The scale the display blocks use for a card on this mat: the item sprite is this many blocks across. */
    public static float sprite() { return cardScale; }

    /** How far a card quad is moved along v (table coordinates) from the playmat position to the middle of its outline. */
    public static float frameShift(boolean mine) { return (mine ? 1f : -1f) * SPRITE_SHIFT * cardScale; }

    /** The sprite-relative shift in blocks (always toward the top edge of the card item). */
    public static float spriteShift() { return SPRITE_SHIFT * cardScale; }

    public static float cardW() { return cardScale * CARD_W_OF_SPRITE; }

    public static float cardH() { return cardScale * CARD_H_OF_SPRITE; }

    /** World position to table coordinates {u, v}. */
    public static float[] local(Vec3 w) {
        double dx = w.x - origin.x, dz = w.z - origin.z;
        return new float[]{(float) (dx * -TableClient.fz + dz * TableClient.fx), (float) (dx * TableClient.fx + dz * TableClient.fz)};
    }

    /**
     * Battle slot {@code n} (0 = Slot 1, 1 = Slot 2) of a side. Slot 1 faces Slot 1: mine is the left one of my two play slots,
     * the opponent's is the left one as I see it (their right), so the corresponding slots sit across from each other.
     */
    public static float[] play(boolean mine, int n) {
        List<Vec3> l = mine ? mineW : oppW;
        float[] a = local(l.get(PlaymatBlock.SLOT_PLAY_LEFT)), b = local(l.get(PlaymatBlock.SLOT_PLAY_RIGHT));
        boolean aIsLeft = a[0] <= b[0];
        float[] r = (n == 0) == aIsLeft ? a : b;
        return new float[]{r[0], r[1] + frameShift(mine)};          // middle of the outline, not of the item sprite
    }

    public static float[] deck(boolean mine) {
        float[] r = local((mine ? mineW : oppW).get(PlaymatBlock.SLOT_DECK));
        return new float[]{r[0], r[1] + frameShift(mine)};
    }

    /** Middle of the two location slots (the seam where the shared location lies). */
    public static float[] seam() {
        float[] a = local(mineW.get(PlaymatBlock.SLOT_LOCATION)), b = local(oppW.get(PlaymatBlock.SLOT_LOCATION));
        return new float[]{(a[0] + b[0]) / 2f, (a[1] + b[1]) / 2f};
    }

    public static final int HIT_MY_DECK = 2, HIT_OPP_BASE = 10;

    /** Ray from the eye onto the table plane: 0/1 = my slot 1/2, 10/11 = the opponent's slot 1/2, 2 = my deck, -1 = nothing. */
    public static int hit(Vec3 eye, Vec3 look) {
        if (!valid || Math.abs(look.y) < 1e-4) return -1;
        double t = (origin.y - eye.y) / look.y;
        if (t < 0 || t > 8) return -1;
        float[] p = local(eye.add(look.scale(t)));
        for (int n = 0; n < 2; n++) {
            if (inside(p, play(true, n))) return n;
            if (inside(p, play(false, n))) return HIT_OPP_BASE + n;
        }
        return inside(p, deck(true)) ? HIT_MY_DECK : -1;
    }

    private static boolean inside(float[] p, float[] c) {
        return Math.abs(p[0] - c[0]) <= SLOT_W / 2f && Math.abs(p[1] - c[1]) <= SLOT_H / 2f;
    }
}
