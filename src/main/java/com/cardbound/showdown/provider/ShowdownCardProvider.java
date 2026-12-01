package com.cardbound.showdown.provider;

import com.cardbound.showdown.core.ShowdownType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Tells Showdown what one card is, in Showdown's own terms. PUBLIC API. A card mod registers one provider
 * ({@link ShowdownProviders#register}) from its mod constructor; it needs no Cardbound Arena and no combat code.
 *
 * A provider supplies identity, a name and a type, nothing more: it must NOT add combat rules, and it must ignore rarity, foil,
 * grade, slab tier and certificate numbers (the same card must give the same answer raw, foiled or graded; strength is per copy and is read by the framework). Values are validated by the server; invalid ones make the card unplayable.
 *
 * Providers should be mutually exclusive: if two providers claim one stack, the first registered wins and a warning is logged.
 * All methods run on the logical server and must be cheap and safe (they may be called for every card of a deck).
 */
public interface ShowdownCardProvider {
    /** Stable provider id (namespace:path). */
    ResourceLocation id();

    /** True if this stack is a card of this provider. */
    boolean supports(ItemStack stack);

    /** Stable id of the card DEFINITION (same for every copy, whatever its grade or foil). */
    ResourceLocation cardId(ItemStack stack);

    /** The name shown in the duel UI. */
    String displayName(ItemStack stack);

    /**
     * No longer used. A card's Power is now the strength tier rolled for each copy when it is pulled (fragile 1 .. super 5, hidden from
     * players), stored on the stack by the framework. Providers do not need to implement this; the answer is ignored.
     */
    @Deprecated
    default int power(ItemStack stack) { return 3; }

    /** Exactly one type. Choose the closest fit; use {@link ShowdownType#NEUTRAL} when nothing fits. */
    ShowdownType type(ItemStack stack);
}
