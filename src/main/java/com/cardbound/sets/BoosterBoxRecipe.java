package com.cardbound.sets;

import com.cardbound.carddef.CardCarriers;
import com.cardbound.storage.CardDyes;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.core.NonNullList;

/**
 * Nine booster packs of the same kind in a 3 x 3 grid make that pack's booster box (a box holds {@link BoosterBoxBlock#PACKS_PER_BOX} packs, so it is the
 * same nine packs back). Works for the built-in set packs, the Mystery pack and the generic data-defined pack ({@code PackSet} tag, any set with card
 * definitions). Packs of different sets, or an add-on pack that has no box, do not craft.
 */
public class BoosterBoxRecipe extends CustomRecipe {
    public BoosterBoxRecipe(ResourceLocation id, CraftingBookCategory category) { super(id, category); }

    @Override
    public boolean matches(CraftingContainer c, Level level) { return !result(c).isEmpty(); }

    @Override
    public ItemStack assemble(CraftingContainer c, RegistryAccess access) { return result(c); }

    @Override
    public boolean canCraftInDimensions(int w, int h) { return w >= 3 && h >= 3; }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer c) { return NonNullList.withSize(c.getContainerSize(), ItemStack.EMPTY); }

    private static ItemStack result(CraftingContainer c) {
        if (c.getWidth() < 3 || c.getHeight() < 3) return ItemStack.EMPTY;
        ItemStack first = ItemStack.EMPTY;
        int packs = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty()) continue;
            if (!(s.getItem() instanceof BoosterPackItem pack)) return ItemStack.EMPTY;
            if (first.isEmpty()) first = s;
            else if (s.getItem() != first.getItem() || !pack.themeSet(s).equals(((BoosterPackItem) first.getItem()).themeSet(first))) return ItemStack.EMPTY;
            packs++;
        }
        if (packs != BoosterBoxBlock.PACKS_PER_BOX) return ItemStack.EMPTY;                // exactly nine, no more, no fewer
        return boxFor(first);
    }

    /** The box that holds these packs, or empty if this kind of pack has none. */
    private static ItemStack boxFor(ItemStack pack) {
        Item item = pack.getItem();
        if (item instanceof MysteryBoosterItem) return new ItemStack(CardCarriers.MYSTERY_BOX.get());
        if (item instanceof DataBoosterItem data) {
            String set = data.themeSet(pack);
            return set.isEmpty() ? ItemStack.EMPTY : SetBoosterBoxItem.of(set);
        }
        if (item instanceof BoosterPackItem p) {
            var pk = SetItems.PACKS.get(p.set());
            var bx = SetItems.BOXES.get(p.set());
            if (pk != null && bx != null && pk.get() == item) return new ItemStack(bx.get());
        }
        return ItemStack.EMPTY;
    }

    @Override
    public RecipeSerializer<?> getSerializer() { return CardDyes.BOOSTER_BOX.get(); }
}
