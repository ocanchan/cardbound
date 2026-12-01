package com.cardbound.showdown.server;

import com.cardbound.card.CardIdentity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * A deck as this addon passes it around is ONE list: the cards in deck order, then the location cards of the Deck Box (up to 5).
 * That keeps every seat, challenge and table record as it was; these helpers split the list where it matters.
 */
public final class DeckParts {
    private DeckParts() {}

    public static boolean isLocation(ItemStack s) { return CardIdentity.isLocation(s); }

    /** Everything that is not a location card, in order: the cards of the deck. */
    public static List<ItemStack> cards(List<ItemStack> deck) {
        List<ItemStack> out = new ArrayList<>();
        if (deck != null) for (ItemStack s : deck) if (!isLocation(s)) out.add(s);
        return out;
    }

    /** The location cards, in order. */
    public static List<ItemStack> locations(List<ItemStack> deck) {
        List<ItemStack> out = new ArrayList<>();
        if (deck != null) for (ItemStack s : deck) if (isLocation(s)) out.add(s);
        return out;
    }
}
