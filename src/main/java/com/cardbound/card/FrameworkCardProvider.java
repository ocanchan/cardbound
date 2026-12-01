package com.cardbound.card;

import com.cardbound.Cardbound;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The built-in provider: any item that implements {@link FrameworkCard}. */
public final class FrameworkCardProvider implements CardProvider {
    public static final ResourceLocation ID = new ResourceLocation(Cardbound.MOD_ID, "native");

    @Override public ResourceLocation id() { return ID; }
    @Override public boolean supports(ItemStack s) { return s.getItem() instanceof FrameworkCard; }
    @Override public boolean supportsItem(Item i) { return i instanceof FrameworkCard; }
    @Override public String setKey(ItemStack s) { return s.getItem() instanceof FrameworkCard c ? c.setKey().toLowerCase(java.util.Locale.ROOT) : ""; }
    @Override public int cost(ItemStack s) { return s.getItem() instanceof FrameworkCard c ? c.cost() : 1; }
    @Override public int power(ItemStack s) { return s.getItem() instanceof FrameworkCard c ? c.power() : 1; }
    @Override public ItemStack packFor(ItemStack s) { return s.getItem() instanceof FrameworkCard c ? c.pack() : ItemStack.EMPTY; }
}
