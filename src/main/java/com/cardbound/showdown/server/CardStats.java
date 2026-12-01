package com.cardbound.showdown.server;

import com.cardbound.card.CardProviders;
import net.minecraft.world.item.ItemStack;

/**
 * Small card helper for the Deck Box reader. A card's Showdown profile (Power, type) comes from the Showdown card providers
 * ({@code com.cardbound.showdown.provider}); its ARENA stats live in the Cardbound (CardProfiles, docs/DATA_GUIDE.md).
 * The old duel "strength" (power + rarity + foil + grade) is gone: collection data never affects a Showdown.
 */
public final class CardStats {
    private CardStats() {}

    public static boolean isCard(ItemStack s) { return CardProviders.isCard(s); }
}
