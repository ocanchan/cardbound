package com.cardbound.storage;

import com.cardbound.sets.BoosterPackItem;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * A Deck Box plus one booster pack of any set (built-in, data-defined or add-on; not the Mystery pack) gives that set's deck box. The pack is used up;
 * the cards inside the box and its custom name are kept, a dye colour is dropped. Another set's pack changes the design again.
 */
public class SetDeckBoxRecipe extends CustomRecipe {
    public SetDeckBoxRecipe(ResourceLocation id, CraftingBookCategory category) { super(id, category); }

    @Override
    public boolean matches(CraftingContainer c, Level level) { return !result(c).isEmpty(); }

    @Override
    public ItemStack assemble(CraftingContainer c, RegistryAccess access) { return result(c); }

    private static ItemStack result(CraftingContainer c) {
        ItemStack box = ItemStack.EMPTY, pack = ItemStack.EMPTY;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty()) continue;
            if (s.getItem() instanceof DeckBoxItem && box.isEmpty()) box = s;
            else if (s.getItem() instanceof BoosterPackItem && pack.isEmpty()) pack = s;
            else return ItemStack.EMPTY;
        }
        if (box.isEmpty() || pack.isEmpty()) return ItemStack.EMPTY;
        String set = ((BoosterPackItem) pack.getItem()).themeSet(pack);
        if (set.isEmpty() || set.equals(DeckBoxItem.setOf(box))) return ItemStack.EMPTY;     // never eat a pack for nothing
        ItemStack out = box.copy();
        out.setCount(1);
        ((DeckBoxItem) out.getItem()).clearColor(out);
        out.getOrCreateTag().putString(DeckBoxItem.SET_TAG, set);
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int w, int h) { return w * h >= 2; }

    @Override
    public RecipeSerializer<?> getSerializer() { return CardDyes.SET_DECK_BOX.get(); }
}
