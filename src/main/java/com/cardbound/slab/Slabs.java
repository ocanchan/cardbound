package com.cardbound.slab;

import com.cardbound.card.CardMeta;
import com.cardbound.card.CardProvider;
import com.cardbound.card.CardProviders;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;


/**
 * Graded slabs: PUBLIC API. A slab holds one card and its grade (copper, gold, diamond or netherite: {@link CardMeta#grade}).
 * Any card from any {@link CardProvider} that has a grade can be slabbed; the Grading Station grades cards that have none. See docs/SLABS.md.
 * Client drawing: {@code com.cardbound.slab.client.SlabGfx}.
 */
public final class Slabs {
    public static final String TAG = "CardboundSlab";

    private Slabs() {}

    /** The card's grade: 0 = not graded, 1 copper .. 4 netherite. */
    public static int gradeOfCard(ItemStack card) {
        return CardProviders.isCard(card) ? CardMeta.grade(card) : SlabGrade.NONE;
    }

    public static boolean isSlab(ItemStack s) { return !s.isEmpty() && s.getItem() instanceof SlabItem; }

    /** True for a card that already has a grade. */
    public static boolean canSlab(ItemStack s) { return !s.isEmpty() && gradeOfCard(s) > SlabGrade.NONE; }

    /** True for a card that has no grade yet: the Grading Station grades it for a flat fee. */
    public static boolean canSubmit(ItemStack s) { return !s.isEmpty() && CardProviders.isCard(s) && gradeOfCard(s) == SlabGrade.NONE; }

    /** True for any card: the Grading Station grades it and rolls a new grade, whatever grade it had before. */
    public static boolean canGrade(ItemStack s) { return !s.isEmpty() && CardProviders.isCard(s); }

    /** A slab with a fresh cert number from this world. The input stack is not changed (the caller removes the card). */
    public static ItemStack create(ServerLevel level, ItemStack card) { return build(card, SlabData.get(level.getServer()).next()); }

    /** A slab without a cert, for GUIs and previews only (never give these to players). */
    public static ItemStack create(ItemStack card) { return build(card, 0); }

    private static ItemStack build(ItemStack card, long cert) {
        ItemStack inner = card.copy();
        inner.setCount(1);
        ItemStack slab = new ItemStack(SlabItems.SLAB.get());
        CompoundTag d = new CompoundTag();
        d.put("Card", inner.save(new CompoundTag()));
        d.putByte("Grade", (byte) gradeOfCard(inner));
        d.putLong("Cert", cert);
        slab.getOrCreateTag().put(TAG, d);
        return slab;
    }

    /** The 8 digit cert number, 0 for previews. */
    public static long cert(ItemStack slab) { return data(slab).getLong("Cert"); }

    private static CompoundTag data(ItemStack slab) {
        CompoundTag t = slab.getTag();
        return t != null && t.contains(TAG, 10) ? t.getCompound(TAG) : new CompoundTag();
    }

    /** A copy of the card inside, or EMPTY. */
    public static ItemStack card(ItemStack slab) {
        CompoundTag d = data(slab);
        return d.contains("Card", 10) ? ItemStack.of(d.getCompound("Card")) : ItemStack.EMPTY;
    }

    /** 0 (empty slab) or 1 copper .. 4 netherite. */
    public static int grade(ItemStack slab) { return SlabGrade.clamp(data(slab).getByte("Grade")); }

    /** The card from a slab (the slab is not changed). */
    public static ItemStack crack(ItemStack slab) { return card(slab); }

    /** The booster pack that goes with this card, for the slab's label (the provider decides); the card itself if it has none. */
    public static ItemStack packFor(ItemStack card) {
        CardProvider p = CardProviders.find(card);
        ItemStack pack = p == null ? ItemStack.EMPTY : p.packFor(card);
        return pack.isEmpty() ? card.copy() : pack;
    }
}
