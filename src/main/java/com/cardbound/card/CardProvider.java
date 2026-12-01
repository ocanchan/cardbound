package com.cardbound.card;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Tells the framework what a card is. PUBLIC API. A mod that has cards registers one provider
 * ({@link CardProviders#register}) from its mod constructor; the framework then treats those items as cards everywhere
 * (slabs, binders, deck boxes, card backs, foil). The framework needs no other mod: Buddycards is just one provider
 * (see {@code compat.buddycards}), loaded only when that mod is present.
 */
public interface CardProvider {
    ResourceLocation id();

    /** True if this stack is a card of this provider. Must be cheap and safe on both sides. */
    boolean supports(ItemStack stack);

    /** Item-level version of {@link #supports}, used on the client at model bake time (no NBT, no tags available yet). */
    boolean supportsItem(Item item);

    /** Lower-case set name ("base", "nether"...), or "" if the card has no set. Used for card backs and set binders. */
    default String setKey(ItemStack stack) { return ""; }

    /** Cost 1..5 and power for the fallback profile of a card that has no data file. */
    default int cost(ItemStack stack) { return 1; }
    default int power(ItemStack stack) { return 1; }

    /** A grade the card already carries from its own mod: 0 none, 1 copper .. 4 netherite. The framework's own grade wins over it. */
    default int grade(ItemStack stack) { return 0; }

    /** A foil level the card already carries from its own mod: 0 none, 1..3. The framework's own foil wins over it. */
    default int foil(ItemStack stack) { return 0; }

    /** False if the card's own mod already draws foil on this item, so the framework must not draw a second one. */
    default boolean frameworkDrawsFoil(Item item) { return true; }

    /** True if this card is a full-art card (shown as FR / FE instead of R / E in a binder's hover info). */
    default boolean fullArt(ItemStack stack) { return false; }

    /** The booster pack that goes with the card, for the slab label, or EMPTY (the slab then shows the card). */
    default ItemStack packFor(ItemStack stack) { return ItemStack.EMPTY; }
}
