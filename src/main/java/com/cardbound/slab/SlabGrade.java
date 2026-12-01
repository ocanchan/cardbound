package com.cardbound.slab;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The grade tiers, lowest to highest: copper, gold, diamond, netherite. A slab uses the card's grade
 * ({@code CardMeta.grade}): 1 = copper ... 4 = netherite, 0 = not graded.
 */
public final class SlabGrade {
    public static final int NONE = 0, COPPER = 1, GOLD = 2, DIAMOND = 3, NETHERITE = 4;

    private static final String[] NAMES = {"", "COPPER", "GOLD", "DIAMOND", "NETHERITE"};
    /** The colours of the grade shown at the top right of a card. */
    private static final int[] COLORS = {0xE0E0E0, 0xB8683A, 0xF5C542, 0x4DE0D8, 0x6A3D9A};

    /** How many of the tier item one sealing costs: 2 copper ingots, 2 gold ingots, 2 diamonds, 1 netherite ingot. */
    private static final int[] FEES = {0, 2, 2, 2, 1};
    /** Sealing time in seconds (before the config multiplier). */
    private static final int[] SECONDS = {0, 20, 40, 90, 180};

    private static ItemStack[] items;

    private SlabGrade() {}

    /** The vanilla item that stands for the tier on the label: copper ingot, gold ingot, diamond, netherite ingot (EMPTY for 0). */
    public static ItemStack item(int grade) {
        if (items == null) {
            items = new ItemStack[]{ItemStack.EMPTY, new ItemStack(Items.COPPER_INGOT), new ItemStack(Items.GOLD_INGOT),
                    new ItemStack(Items.DIAMOND), new ItemStack(Items.NETHERITE_INGOT)};
        }
        return items[clamp(grade)];
    }

    /** Rolls a tier for a card handed in ungraded, by the weights in {@code cardbound-slabs.toml}. */
    public static int roll(net.minecraft.util.RandomSource rnd) {
        int[] w = {SlabConfig.W_COPPER.get(), SlabConfig.W_GOLD.get(), SlabConfig.W_DIAMOND.get(), SlabConfig.W_NETHERITE.get()};
        int total = w[0] + w[1] + w[2] + w[3];
        if (total <= 0) return COPPER;
        int r = rnd.nextInt(total);
        for (int i = 0; i < 4; i++) { if (r < w[i]) return i + 1; r -= w[i]; }
        return COPPER;
    }

    public static int clamp(int grade) { return Math.max(NONE, Math.min(NETHERITE, grade)); }

    /** "COPPER", "GOLD", "DIAMOND" or "NETHERITE" ("" for 0). */
    public static String name(int grade) { return NAMES[clamp(grade)]; }

    /** RGB of the grade box on the label. */
    public static int color(int grade) { return COLORS[clamp(grade)]; }

    public static int feeCount(int grade) { return FEES[clamp(grade)]; }

    /** Ticks the Grading Station needs to seal a card of this grade. */
    public static int sealTicks(int grade) {
        return Math.max(20, (int) (SECONDS[clamp(grade)] * 20 * SlabConfig.TIME_MULTIPLIER.get()));
    }

    /** The label box background: a dark shade of the tier colour, so the tier icon stands out. */
    public static int dark(int grade) { return scale(color(grade), 0.4f); }

    /** Bright colour for the rank pips that are lit. */
    public static int lit(int grade) { return scale(color(grade), 1.3f); }

    /** Colour of the rank pips that are not lit. */
    public static int unlit(int grade) { return scale(dark(grade), 0.7f); }

    private static int scale(int rgb, float f) {
        int r = Math.min(255, (int) ((rgb >> 16 & 255) * f)), g = Math.min(255, (int) ((rgb >> 8 & 255) * f)), b = Math.min(255, (int) ((rgb & 255) * f));
        return r << 16 | g << 8 | b;
    }
}
