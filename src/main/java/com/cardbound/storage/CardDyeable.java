package com.cardbound.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * An item with ONE dye colour, stored as {@code display.color} (the same place leather armour keeps it). Unlike leather armour this does
 * not implement {@code DyeableLeatherItem} on purpose: the vanilla armour-dye recipe MIXES the new dye into the colour already there, which
 * is wrong for a binder or a playmat. With this, {@link CardDyeRecipe} sets the colour to exactly the dye you use, and
 * {@link CardDyes#WASH} washes it off in a water cauldron. Addons: implement it on your item, tint with {@code StorageClient.TINT},
 * and put {@code CardDyes.WASH} in {@code CauldronInteraction.WATER}.
 */
public interface CardDyeable {
    /** The colour of an undyed item. */
    int defaultColor();

    /** False for a stack whose look is fixed (a set deck box): the dye recipe then ignores it. */
    default boolean canDye(ItemStack stack) { return true; }

    default boolean hasCustomColor(ItemStack stack) {
        CompoundTag display = stack.getTagElement("display");
        return display != null && display.contains("color", Tag.TAG_ANY_NUMERIC);
    }

    default int getColor(ItemStack stack) {
        CompoundTag display = stack.getTagElement("display");
        return display != null && display.contains("color", Tag.TAG_ANY_NUMERIC) ? display.getInt("color") : defaultColor();
    }

    default void setColor(ItemStack stack, int rgb) { stack.getOrCreateTagElement("display").putInt("color", rgb & 0xFFFFFF); }

    default void clearColor(ItemStack stack) {
        CompoundTag display = stack.getTagElement("display");
        if (display != null && display.contains("color")) display.remove("color");
    }
}
