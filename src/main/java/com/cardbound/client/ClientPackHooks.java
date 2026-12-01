package com.cardbound.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Only ever loaded on the client (called through DistExecutor from {@code PackRevealPacket}). */
public final class ClientPackHooks {
    private ClientPackHooks() {}

    public static void openPackReveal(List<ItemStack> cards) {
        if (cards.isEmpty()) return;
        Minecraft.getInstance().setScreen(new PackRevealScreen(cards));
    }
}
