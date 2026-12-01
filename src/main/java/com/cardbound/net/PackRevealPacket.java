package com.cardbound.net;

import com.cardbound.client.ClientPackHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/** Server -> client: the cards a pack just gave, to be shown by the pack opening screen. Display only: the cards are already in the inventory. */
public record PackRevealPacket(List<ItemStack> cards) {
    public static final int MAX_CARDS = 32;

    public static void encode(PackRevealPacket p, FriendlyByteBuf buf) {
        int n = Math.min(p.cards.size(), MAX_CARDS);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) buf.writeItem(p.cards.get(i));
    }

    public static PackRevealPacket decode(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), MAX_CARDS);
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < n; i++) list.add(buf.readItem());
        return new PackRevealPacket(list);
    }

    public static void handle(PackRevealPacket p, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPackHooks.openPackReveal(p.cards));
        ctx.get().setPacketHandled(true);
    }
}
