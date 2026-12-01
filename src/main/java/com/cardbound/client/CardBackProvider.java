package com.cardbound.client;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Decides the back of a card in code. PUBLIC API (client side). Register one with {@link CardBacks#register}.
 * It competes with the JSON designs: the one with the higher priority wins (a provider beats a JSON design of the same priority).
 */
@FunctionalInterface
public interface CardBackProvider {
    /** @return the back for this card, or {@code null} if this provider has no opinion (the other designs are considered). */
    @Nullable CardBackStyle styleFor(ItemStack card);
}
