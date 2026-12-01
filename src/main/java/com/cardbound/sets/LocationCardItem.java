package com.cardbound.sets;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A location card. Its item id is also the id of the battle location it stands for ({@code cardbound:sunlit_meadow}), whose rules are in
 * {@code data/cardbound/cardbound/locations/}. The card is a landscape card drawn turned a quarter so it fits the portrait card shape.
 * It is not a unit card: it is not a {@code FrameworkCard}, so it cannot go in a deck. The playmat takes it in the location slot only.
 */
public class LocationCardItem extends Item {
    private final SetLocations.LocDef def;

    public LocationCardItem(SetLocations.LocDef def) {
        super(new Item.Properties().rarity(Rarity.RARE));
        this.def = def;
    }

    public SetLocations.LocDef def() { return def; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.cardbound.location_card.set." + def.set()).withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("item.cardbound." + def.id() + ".tip").withStyle(ChatFormatting.GRAY));
    }
}
