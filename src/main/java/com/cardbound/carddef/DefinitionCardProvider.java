package com.cardbound.carddef;

import com.cardbound.Cardbound;
import com.cardbound.card.CardProvider;
import com.cardbound.sets.DataBoosterItem;
import com.cardbound.sets.SetItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;

/**
 * The built-in provider for definition-based cards: a stack of {@code cardbound:card} whose CardId names a loaded UNIT definition is a card.
 * Location carriers are deliberately not cards here (they go in location slots, not decks). {@code supportsItem} can only say "this is the
 * unit carrier": at model bake time there is no CardId to look at.
 */
public final class DefinitionCardProvider implements CardProvider {
    public static final ResourceLocation ID = new ResourceLocation(Cardbound.MOD_ID, "definition");

    @Override public ResourceLocation id() { return ID; }

    @Override public boolean supports(ItemStack s) {
        CardDefinition d = CardItem.definition(s);
        return d != null && d.kind() == CardKind.UNIT;
    }

    @Override public boolean supportsItem(Item i) { return i instanceof CardItem c && c.kind() == CardKind.UNIT; }

    @Override public String setKey(ItemStack s) {
        CardDefinition d = CardItem.definition(s);
        return d == null ? "" : d.set();
    }

    @Override public int cost(ItemStack s) {
        CardDefinition d = CardItem.definition(s);
        return d == null ? 1 : d.cost();
    }

    @Override public int power(ItemStack s) {
        CardDefinition d = CardItem.definition(s);
        return d == null ? 1 : d.attack();
    }

    /** The set's own booster pack if the framework has one, else the generic booster for that set. */
    @Override public ItemStack packFor(ItemStack s) {
        String set = setKey(s);
        if (set.isEmpty()) return ItemStack.EMPTY;
        RegistryObject<Item> own = SetItems.PACKS.get(set);
        return own != null ? new ItemStack(own.get()) : DataBoosterItem.of(set);
    }
}
