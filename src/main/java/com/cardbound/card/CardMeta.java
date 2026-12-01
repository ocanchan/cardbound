package com.cardbound.card;

import com.cardbound.slab.SlabGrade;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * The framework's own grade and foil of a card, stored on the stack ({@code CardboundGrade}, {@code CardboundFoil}). PUBLIC API.
 * They win over whatever the card's own mod reports, so a card is graded or foiled the same way whichever mod made it.
 */
public final class CardMeta {
    public static final String GRADE = "CardboundGrade", FOIL = "CardboundFoil", STRENGTH = "CardboundStrength";
    public static final int MAX_FOIL = 3;

    private CardMeta() {}

    /** 0 none, 1 copper .. 4 netherite. */
    public static int grade(ItemStack s) {
        int own = own(s, GRADE);
        if (own > 0) return SlabGrade.clamp(own);
        CardProvider p = CardProviders.find(s);
        return p == null ? 0 : SlabGrade.clamp(p.grade(s));
    }

    /** 0 none, 1..3 (three foil looks). */
    public static int foil(ItemStack s) {
        int own = own(s, FOIL);
        if (own > 0) return Mth.clamp(own, 0, MAX_FOIL);
        CardProvider p = CardProviders.find(s);
        return p == null ? 0 : Mth.clamp(p.foil(s), 0, MAX_FOIL);
    }

    /**
     * The Showdown strength rolled for this copy when it was pulled ({@link CardStrength}); {@link CardStrength#DEFAULT} (standard) when
     * the copy never got one. Players never see it.
     */
    public static CardStrength strength(ItemStack s) {
        int own = own(s, STRENGTH);
        return own > 0 ? CardStrength.fromPower(own) : CardStrength.DEFAULT;
    }

    /** True if this copy carries a rolled strength. */
    public static boolean hasStrength(ItemStack s) { return own(s, STRENGTH) > 0; }

    public static void setStrength(ItemStack s, CardStrength strength) { put(s, STRENGTH, strength.power()); }

    public static void setGrade(ItemStack s, int grade) { put(s, GRADE, SlabGrade.clamp(grade)); }

    public static void setFoil(ItemStack s, int foil) { put(s, FOIL, Mth.clamp(foil, 0, MAX_FOIL)); }

    private static int own(ItemStack s, String key) {
        CompoundTag t = s.getTag();
        return t == null ? 0 : t.getByte(key);
    }

    private static void put(ItemStack s, String key, int v) {
        if (v <= 0) {
            if (s.getTag() != null) { s.getTag().remove(key); if (s.getTag().isEmpty()) s.setTag(null); }
        } else s.getOrCreateTag().putByte(key, (byte) v);
    }
}
