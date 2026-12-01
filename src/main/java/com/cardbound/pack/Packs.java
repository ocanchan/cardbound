package com.cardbound.pack;

import com.cardbound.card.CardMeta;
import com.cardbound.card.CardStrength;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Random;

/** Helpers for addon packs. PUBLIC API. */
public final class Packs {
    /** Chance (percent) for each of the three foil looks when a card becomes foil: look 1 is the common one. */
    private static final int LOOK_2 = 22, LOOK_3 = 8;

    private Packs() {}

    /** A random foil look 1..3 (70 / 22 / 8 percent). */
    public static int rollFoil(Random rng) {
        int r = rng.nextInt(100);
        return r < LOOK_3 ? 3 : r < LOOK_3 + LOOK_2 ? 2 : 1;
    }

    /**
     * Rolls a random Showdown strength for each of these cards and stores it on the stack ({@link CardMeta#setStrength}). Call it on every
     * card of a pack you open yourself, right after you made the stacks; the framework's booster packs do. Do not call it on location cards.
     */
    public static void rollStrength(List<ItemStack> cards, Random rng) {
        for (ItemStack c : cards) CardMeta.setStrength(c, CardStrength.roll(rng));
    }

    /**
     * Makes sure a pack's cards hold at least one foil: if none is foil yet, a random one becomes foil.
     * Use it in your own pack item after you rolled the cards; the framework's booster packs do.
     */
    public static void ensureFoil(List<ItemStack> cards, Random rng) {
        if (cards.isEmpty()) return;
        for (ItemStack c : cards) if (CardMeta.foil(c) > 0) return;
        CardMeta.setFoil(cards.get(rng.nextInt(cards.size())), rollFoil(rng));
    }
}
