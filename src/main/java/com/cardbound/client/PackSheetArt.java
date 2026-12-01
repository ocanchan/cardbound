package com.cardbound.client;

import com.cardbound.card.CardProviders;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The booster pack's real texture sheet (the same PNG the 3D pack item uses: {@code textures/item/pack_sheet/<set>.png}, layout in
 * item_sheet_layout.py), read for the opening animation so the pack that floats up on screen IS the pack from the inventory,
 * re-skins by resource pack included. Regions are given in base 64x64 sheet coordinates; sheets of 128, 256 ... are scaled evenly.
 */
final class PackSheetArt {
    // regions of the PACK sheet (x, y, w, h in base 64x64 pixels), see tools/item_sheet_layout.py
    static final int[] FRONT = {0, 0, 8, 10}, BACK = {12, 0, 8, 10}, SIDE_L = {24, 0, 2, 10}, SIDE_R = {32, 0, 2, 10},
            CRIMP_TOP = {0, 18, 8, 2}, CRIMP_BOTTOM = {12, 18, 8, 2};
    /** The pack in "pack units" (1 unit = 1 base sheet pixel): 8 wide, crimp 2 + pouch 10 + crimp 2 = 14 tall, 2 thick. */
    static final int W = 8, H = 14, DEPTH = 2, POUCH_TOP = -5, POUCH_BOTTOM = 5;

    private final ResourceLocation tex;
    private final int size, scale;
    /** ARGB of the sheet's EDGE region (one flat colour): used for the torn edge. */
    final int edge;

    private PackSheetArt(ResourceLocation tex, int size, int edge) {
        this.tex = tex;
        this.size = size;
        this.scale = Math.max(1, size / 64);
        this.edge = edge;
    }

    /** The set the opened pack belongs to: the cards' common set, "mystery" if they come from several sets, "" if unknown. */
    static String setOf(List<ItemStack> cards) {
        Set<String> sets = new HashSet<>();
        for (ItemStack c : cards) {
            String s = CardProviders.setKey(c);
            if (s != null && !s.isEmpty()) sets.add(s.toLowerCase(Locale.ROOT));
        }
        if (sets.size() > 1) return "mystery";
        return sets.isEmpty() ? "" : sets.iterator().next();
    }

    /** Loads the sheet of this set (the default sheet if the set has none); null if it cannot be read, then the code-drawn pack is used. */
    static PackSheetArt load(String set) {
        try {
            ResourceLocation tex = SetSheets.packTexture(set);
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(tex); NativeImage img = NativeImage.read(in)) {
                int size = img.getWidth();
                if (size < 64 || img.getHeight() != size) return null;
                int sc = Math.max(1, size / 64);
                int p = img.getPixelRGBA(26 * sc, 20 * sc);                        // NativeImage is ABGR
                int argb = (p & 0xFF000000) | ((p & 0xFF) << 16) | (p & 0xFF00) | ((p >> 16) & 0xFF);
                if ((argb >>> 24) == 0) argb = 0xFF202030;
                return new PackSheetArt(tex, size, argb);
            }
        } catch (Exception e) {
            return null;
        }
    }

    /** Draws a region at the current pose: dest x 0..w (pack units, the caller scales/translates), y..y+h. */
    void blit(GuiGraphics gg, int[] r, int y) {
        gg.blit(tex, 0, y, r[2], r[3], r[0] * scale, r[1] * scale, r[2] * scale, r[3] * scale, size, size);
    }
}
