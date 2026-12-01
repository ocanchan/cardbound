package com.cardbound.storage;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceLocation;

/** One {@link CardDyeable} item plus one dye gives that item in exactly the dye's colour, whatever colour it had before (no mixing). */
public class CardDyeRecipe extends CustomRecipe {
    public CardDyeRecipe(ResourceLocation id, CraftingBookCategory category) { super(id, category); }

    @Override
    public boolean matches(CraftingContainer c, Level level) {
        int items = 0, dyes = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof CardDyeable d && d.canDye(s)) items++;
            else if (s.getItem() instanceof DyeItem) dyes++;
            else return false;
        }
        return items == 1 && dyes == 1;
    }

    @Override
    public ItemStack assemble(CraftingContainer c, RegistryAccess access) {
        ItemStack out = ItemStack.EMPTY;
        int rgb = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (s.getItem() instanceof CardDyeable) { out = s.copy(); out.setCount(1); }
            else if (s.getItem() instanceof DyeItem d) rgb = d.getDyeColor().getTextColor();
        }
        if (out.isEmpty()) return ItemStack.EMPTY;
        ((CardDyeable) out.getItem()).setColor(out, rgb);
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int w, int h) { return w * h >= 2; }

    @Override
    public RecipeSerializer<?> getSerializer() { return CardDyes.SERIALIZER.get(); }
}
