package com.cardbound.slab;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.Event;

import javax.annotation.Nullable;

/** Posted on the Forge event bus (server side) when a player seals a card in a slab. Not cancellable. */
public class SlabCreatedEvent extends Event {
    private final ServerPlayer player;
    private final ItemStack slab, card;
    private final int grade;

    public SlabCreatedEvent(@Nullable ServerPlayer player, ItemStack slab, ItemStack card, int grade) {
        this.player = player; this.slab = slab; this.card = card; this.grade = grade;
    }

    @Nullable public ServerPlayer player() { return player; }
    public ItemStack slab() { return slab; }
    public ItemStack card() { return card; }
    /** 1 copper .. 4 netherite. */
    public int grade() { return grade; }
}
