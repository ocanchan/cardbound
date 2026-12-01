package com.cardbound.pack;

import com.cardbound.net.FrameworkNetwork;
import com.cardbound.net.PackRevealPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The pack opening animation. PUBLIC API.
 * <p>
 * Framework packs ({@code BoosterPackItem}) call {@link #send} themselves. Packs of other mods are picked up by {@link PackWatcher}
 * (it notices the cards that appear when a pack is right-clicked), so most addons need to do nothing. An addon with its own pack item that
 * wants an exact reveal (or a pack opened some other way, for example by a block) calls {@link #send} with the cards it gave.
 * Only call it AFTER the cards are in the player's inventory (or dropped): the screen is just a show, nothing is given by it.
 */
public final class PackReveal {
    private PackReveal() {}

    /** Shows the pack opening screen with these cards (max 32, one stack of 1 per card). Server side only. */
    public static void send(ServerPlayer player, List<ItemStack> cards) {
        if (cards == null || cards.isEmpty()) return;
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : cards) {
            if (s.isEmpty() || out.size() >= PackRevealPacket.MAX_CARDS) continue;
            ItemStack one = s.copy();
            one.setCount(1);
            out.add(one);
        }
        if (!out.isEmpty()) FrameworkNetwork.sendTo(player, new PackRevealPacket(out));
    }
}
