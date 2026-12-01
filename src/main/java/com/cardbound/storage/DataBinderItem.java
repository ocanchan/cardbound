package com.cardbound.storage;

import com.cardbound.carddef.CardCarriers;
import com.cardbound.carddef.CardDefRules;
import com.cardbound.carddef.CardDefinitions;
import com.cardbound.carddef.CardKind;
import com.cardbound.carddef.CarrierConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A binder for ANY set that has card definitions: {@code cardbound:set_binder} with a {@code BinderSet} tag ({@code {BinderSet:"myset"}}).
 * It works like the framework's per-set binders (takes only that set's cards, dyeable) but its set comes from the stack, so an addon made
 * only of data files gets set binders without registering an item.
 *
 * <p><b>Pages.</b> Every set has a different number of cards, so the length is per stack: the {@code BinderPages} tag
 * ({@code {BinderSet:"myset",BinderPages:112}}) sets it, 9 sleeves a page. Without the tag it is one page per 9 unit cards of the set.
 * Either way it is never fewer pages than the cards already inside need (a binder never deletes cards) and never more than
 * {@code maxBinderPages} in {@code cardbound-carriers.toml} (default 60; a set of 1000 cards needs 112).
 *
 * <p>The cover colour defaults to a colour made from the set key until the binder is dyed. It opens with the plain cover (no per-set 3D cover).
 */
public final class DataBinderItem extends BinderItem {
    public static final String SET_TAG = "BinderSet";
    public static final String PAGES_TAG = "BinderPages";

    public DataBinderItem(Properties props) { super(props); }

    /** A stack of the set binder for this set, with as many pages as the set's cards need. */
    public static ItemStack of(String set) { return of(set, 0); }

    /** A stack of the set binder for this set with this many pages (0 = as many as the set's cards need). */
    public static ItemStack of(String set, int pages) {
        ItemStack s = new ItemStack(CardCarriers.SET_BINDER.get());
        CompoundTag t = s.getOrCreateTag();
        t.putString(SET_TAG, set);
        if (pages > 0) t.putInt(PAGES_TAG, pages);
        return s;
    }

    @Override
    protected String setKeyOf(ItemStack stack) {
        CompoundTag t = stack.getTag();
        return t != null && t.contains(SET_TAG, Tag.TAG_STRING) ? t.getString(SET_TAG) : "";
    }

    /** The page count the stack asks for: its {@code BinderPages} tag if it has a positive one, else one page per 9 unit cards of its set (at least 1). */
    public int requestedPages(ItemStack stack) {
        CompoundTag t = stack.getTag();
        if (t != null && t.contains(PAGES_TAG, Tag.TAG_ANY_NUMERIC) && t.getInt(PAGES_TAG) > 0) return t.getInt(PAGES_TAG);
        return CardDefRules.pagesFor(CardDefinitions.ofSet(setKeyOf(stack), CardKind.UNIT).size());
    }

    /** The requested pages, but never fewer than the cards inside need, and never more than the configured maximum (unless the cards inside already need more). */
    @Override
    public int pages(ItemStack stack) {
        int needed = ItemBackedContainer.slotsNeeded(stack) == 0 ? 0 : CardDefRules.pagesFor(ItemBackedContainer.slotsNeeded(stack));
        return CardDefRules.binderPages(requestedPages(stack), needed, CarrierConfig.MAX_BINDER_PAGES.get());
    }

    /** The dye colour if dyed, else a colour made from the set key. */
    @Override
    public int getColor(ItemStack stack) {
        if (hasCustomColor(stack)) return super.getColor(stack);
        return colorOfSet(setKeyOf(stack));
    }

    /** A stable, pleasant cover colour for a set key (empty key: the standard binder blue). */
    public static int colorOfSet(String set) {
        if (set.isEmpty()) return DEFAULT_COLOR;
        float hue = (set.hashCode() & 0xFFFF) / 65535f;
        return Mth.hsvToRgb(hue, 0.65f, 0.62f);
    }

    @Override
    public Component getName(ItemStack stack) {
        String set = setKeyOf(stack);
        return set.isEmpty() ? super.getName(stack) : Component.translatable("item.cardbound.set_binder.named", CardDefRules.humanize(set));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tip, flag);
        tip.add(Component.translatable("item.cardbound.set_binder.pages", pages(stack)).withStyle(ChatFormatting.DARK_GRAY));
    }
}
