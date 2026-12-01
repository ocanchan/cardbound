package com.cardbound.card;

import net.minecraft.world.item.ItemStack;

/**
 * Put this on your own card item class and the framework treats it as a card with no provider code. PUBLIC API.
 * All methods have defaults; override what you need.
 */
public interface FrameworkCard {
    default int cost() { return 1; }
    default int power() { return 1; }
    default String setKey() { return ""; }
    /** The booster pack for the slab label, or EMPTY. */
    default ItemStack pack() { return ItemStack.EMPTY; }
}
