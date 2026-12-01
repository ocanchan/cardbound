package com.cardbound.storage;

import net.minecraft.network.FriendlyByteBuf;

/**
 * What a card container (deck box, binder) holds and accepts. {@code setKey} "" = any card, a set key = only cards of that set, {@link #ANY_ITEM} = any item at all.
 * {@code copyLimit} > 0 limits copies of the same card across the container (decks); 0 = no limit (binders).
 * {@code lockedHotbar} is the hotbar slot (0-8) of the item that is open: it can't be moved while its screen is up; -1 = none.
 * {@code locationSlots} extra slots after the grid that take location cards only, one of each (a deck box has 5); 0 = none.
 */
public record StorageRules(int rows, int cols, int maxPerSlot, String setKey, int copyLimit, int lockedHotbar, int locationSlots) {
    /** A container without location slots (binders). */
    public StorageRules(int rows, int cols, int maxPerSlot, String setKey, int copyLimit, int lockedHotbar) {
        this(rows, cols, maxPerSlot, setKey, copyLimit, lockedHotbar, 0);
    }

    public void write(FriendlyByteBuf b) {
        b.writeVarInt(rows).writeVarInt(cols).writeVarInt(maxPerSlot).writeUtf(setKey).writeVarInt(copyLimit).writeVarInt(lockedHotbar + 1)
                .writeVarInt(locationSlots);
    }

    public static StorageRules read(FriendlyByteBuf b) {
        return new StorageRules(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readUtf(), b.readVarInt(), b.readVarInt() - 1, b.readVarInt());
    }

    /** {@code setKey} of a container that takes ANY item, not only cards (the blank binder). */
    public static final String ANY_ITEM = "*";

    public boolean anyItem() { return ANY_ITEM.equals(setKey); }

    /** The card slots (the grid). */
    public int size() { return rows * cols; }

    /** The card slots plus the location slots that follow them (a deck box has 5 of those, binders none). */
    public int total() { return rows * cols + locationSlots; }
}
