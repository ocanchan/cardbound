package com.cardbound.showdown.net;

import com.cardbound.showdown.core.Card;
import com.cardbound.showdown.core.ShowdownType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/**
 * A card as the client displays it: the stack for the artwork plus the server's validated name and type (never its strength).
 * The client never sends these back and the server never reads them from a client: they are display data only.
 */
public record CardView(ItemStack stack, String name, String typeId) {
    public static CardView of(ItemStack stack, Card card) {
        ItemStack one = stack.copy();
        one.setCount(1);
        return new CardView(one, card.name(), card.type().id());
    }

    public ShowdownType type() {
        ShowdownType t = ShowdownType.byId(typeId);
        return t == null ? ShowdownType.NEUTRAL : t;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeItem(stack);
        buf.writeUtf(name, 64);
        buf.writeUtf(typeId, 16);
    }

    public static CardView read(FriendlyByteBuf buf) {
        return new CardView(buf.readItem(), buf.readUtf(64), buf.readUtf(16));
    }
}
