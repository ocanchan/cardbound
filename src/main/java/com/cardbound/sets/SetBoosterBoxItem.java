package com.cardbound.sets;

import com.cardbound.carddef.CardCarriers;
import com.cardbound.carddef.CardDefRules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** {@code cardbound:set_booster_box} with a {@code BoxSet} tag ({@code {BoxSet:"myset"}}). */
public final class SetBoosterBoxItem extends BlockItem {
    public static final String SET_TAG = "BoxSet";

    public SetBoosterBoxItem(Block block, Properties props) { super(block, props); }

    public static ItemStack of(String set) {
        ItemStack s = new ItemStack(CardCarriers.SET_BOX.get());
        if (!set.isEmpty()) s.getOrCreateTag().putString(SET_TAG, set);
        return s;
    }

    public static String setOf(ItemStack stack) {
        CompoundTag t = stack.getTag();
        return t == null ? "" : t.getString(SET_TAG);
    }

    @Override
    public Component getName(ItemStack stack) {
        String set = setOf(stack);
        return set.isEmpty() ? super.getName(stack) : Component.translatable("block.cardbound.set_booster_box.named", CardDefRules.humanize(set));
    }
}
