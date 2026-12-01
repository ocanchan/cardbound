package com.cardbound.sets;

import com.cardbound.card.FrameworkCard;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** One card of the framework's own sets. A {@link FrameworkCard}, so the framework already treats it as a card everywhere (duels, binders, slabs). */
public class SetCardItem extends Item implements FrameworkCard {
    private final SetCards.Def def;

    public SetCardItem(SetCards.Def def) {
        super(new Item.Properties().rarity(def.rarity()));
        this.def = def;
    }

    public SetCards.Def def() { return def; }

    @Override public int cost() { return def.cost(); }
    @Override public int power() { return def.attack(); }
    @Override public String setKey() { return def.set(); }

    /** The pack this card comes from, so a card can be traced to its set (and a slab shows it). */
    @Override public ItemStack pack() { return new ItemStack(SetItems.PACKS.get(def.set()).get()); }
}
