package com.cardbound.slab.client;

import net.minecraft.client.gui.Font;
import net.minecraft.world.item.ItemStack;

/**
 * Where a slab gets painted. All coordinates are in "texture pixels": the slab is 140 x 196, origin at the top left.
 * One painter ({@link SlabDraw}) serves both the flat GUI version and the 3D item.
 */
interface SlabCanvas {
    Font font();

    /** A filled rectangle (ARGB). */
    void rect(float x0, float y0, float x1, float y1, int argb);

    /** An item drawn on top of the label (in front of the case), centred on (cx, cy); same scale as {@link #card}. */
    void badge(ItemStack item, float cx, float cy, float scale);

    /** Text with its top-left corner at (x, y). {@code scale} 1 = normal font size (8 texture pixels tall). */
    void text(String s, float x, float y, float scale, int rgb);

    /** A card item centred on (cx, cy); {@code scale} = texture pixels per item pixel (the item is 16 item pixels wide). */
    void card(ItemStack card, float cx, float cy, float scale);
}
