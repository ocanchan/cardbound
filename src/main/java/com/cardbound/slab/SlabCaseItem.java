package com.cardbound.slab;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** An empty slab case: the supply the Grading Station uses up to seal a card. It does nothing on its own. */
public class SlabCaseItem extends Item {
    public SlabCaseItem(Properties p) { super(p); }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.cardbound.slab_case").withStyle(ChatFormatting.GRAY));
    }
}
