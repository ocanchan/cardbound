package com.cardbound.slab.client;

import com.cardbound.slab.SlabGrade;
import com.cardbound.slab.Slabs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** The slab's layout and its dynamic parts: the card, the booster pack, the tier item (copper ingot, gold ingot, diamond, netherite ingot) and the rank pips. The case is the slab_front.png picture. */
final class SlabDraw {
    static final int TEX_W = 140, TEX_H = 196;
    /** Centre of the window and the card size: a card is 8 x 12 item pixels, so this scale gives a 76 x 114 card. */
    static final float CARD_X = 70, CARD_Y = 121, CARD_SCALE = 9.5f;

    private static final Map<CompoundTag, ItemStack> CARDS = Collections.synchronizedMap(new WeakHashMap<>());

    private SlabDraw() {}

    /** The card inside, cached per stack data so a slab on screen does not rebuild its card every frame. */
    static ItemStack cardOf(ItemStack slab) {
        CompoundTag t = slab.getTag();
        if (t == null) return ItemStack.EMPTY;
        ItemStack c = CARDS.get(t);
        if (c == null) { c = Slabs.card(slab); CARDS.put(t, c); }
        return c;
    }

    static void paint(SlabCanvas c, ItemStack slab) {
        ItemStack card = cardOf(slab);
        int grade = Slabs.grade(slab);
        if (!card.isEmpty()) c.card(card, CARD_X, CARD_Y, CARD_SCALE);

        // the booster pack on red (left of the label)
        c.rect(14, 13, 46, 49, 0xFFC8202F);
        if (!card.isEmpty()) c.badge(Slabs.packFor(card), 30, 31, 1.6f);

        // grade box (right of the label): the tier icon and four rank pips, lit up to the grade
        c.rect(50, 13, 126, 49, 0xFF000000 | SlabGrade.dark(grade));
        if (grade > 0) c.badge(SlabGrade.item(grade), 74, 31, 2.0f);
        for (int r = 0; r < 4; r++) {
            int y = 41 - r * 8;
            c.rect(102, y, 116, y + 6, 0xFF000000 | (r < grade ? SlabGrade.lit(grade) : SlabGrade.unlit(grade)));
        }
    }
}
