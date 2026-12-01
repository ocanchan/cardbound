package com.cardbound.carddef;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The one registered item that stands for every definition-based card of its kind: {@code cardbound:card} (unit cards) and
 * {@code cardbound:location_card} (location cards). WHICH card a stack is lives in its {@code CardId} tag; what that card means (name,
 * rarity, stats) is its {@link CardDefinition}. Foil and grade stay separate per-copy tags ({@code CardMeta}). Adding a card needs a data
 * file, not another item. A stack with a missing or unknown CardId is not a card: it shows as "Unknown Card" and nothing treats it as one.
 */
public class CardItem extends Item {
    public static final String CARD_ID = "CardId";

    private final CardKind kind;

    public CardItem(CardKind kind, Item.Properties props) {
        super(props);
        this.kind = kind;
    }

    public CardKind kind() { return kind; }

    /** The CardId of a stack of a card carrier, or null (not a carrier, no tag, or not a valid id). Never throws. */
    @Nullable
    public static ResourceLocation getCardId(ItemStack s) {
        if (!(s.getItem() instanceof CardItem)) return null;
        CompoundTag t = s.getTag();
        if (t == null || !t.contains(CARD_ID, Tag.TAG_STRING)) return null;
        return ResourceLocation.tryParse(t.getString(CARD_ID));
    }

    /** The definition of a carrier stack, or null if its CardId is missing, unknown, or of the other kind than this carrier. */
    @Nullable
    public static CardDefinition definition(ItemStack s) {
        if (!(s.getItem() instanceof CardItem item)) return null;
        ResourceLocation id = getCardId(s);
        if (id == null) return null;
        CardDefinition d = CardDefinitions.get(id);
        return d != null && d.kind() == item.kind ? d : null;
    }

    /** A new stack of the right carrier for this definition. */
    public static ItemStack create(CardDefinition d) { return create(d.id(), d.kind()); }

    public static ItemStack create(ResourceLocation id, CardKind kind) {
        ItemStack s = new ItemStack((kind == CardKind.LOCATION ? CardCarriers.LOCATION_CARD : CardCarriers.CARD).get());
        s.getOrCreateTag().putString(CARD_ID, id.toString());
        return s;
    }

    /** The lang key of a card's name: the same one the original per-card items used ({@code item.cardbound.zombie}), so existing translations keep working. */
    public static String langKey(ResourceLocation id) {
        return "item." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }

    @Override
    public Component getName(ItemStack stack) {
        CardDefinition d = definition(stack);
        if (d == null) return Component.translatable("item.cardbound.card.unknown");
        return Component.translatableWithFallback(langKey(d.id()), d.name());
    }

    @Override
    public Rarity getRarity(ItemStack stack) {
        CardDefinition d = definition(stack);
        return d == null ? Rarity.COMMON : d.rarity();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        CardDefinition d = definition(stack);
        if (d == null) {
            ResourceLocation id = getCardId(stack);
            if (id != null) tip.add(Component.literal(id.toString()).withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        if (d.kind() == CardKind.LOCATION && !d.set().isEmpty())
            tip.add(Component.translatableWithFallback("item.cardbound.location_card.set." + d.set(), "Location, " + CardDefRules.humanize(d.set())).withStyle(ChatFormatting.AQUA));
        if (!d.description().isEmpty())
            tip.add(Component.translatableWithFallback(langKey(d.id()) + ".tip", d.description()).withStyle(ChatFormatting.GRAY));
        if (flag.isAdvanced()) tip.add(Component.literal(d.id().toString()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
