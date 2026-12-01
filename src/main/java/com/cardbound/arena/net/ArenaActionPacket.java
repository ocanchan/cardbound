package com.cardbound.arena.net;

import com.cardbound.arena.ArenaService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> server: something the player did on the arena screen. The server validates everything.
 * DEPLOY: a = index in your hand, b = location, c = slot (-1 = first free slot).
 * RETRACT: b = location, c = slot.   END_TURN / FORFEIT: no arguments.
 */
public record ArenaActionPacket(int action, int a, int b, int c) {
    public static final int DEPLOY = 0, RETRACT = 1, END_TURN = 2, FORFEIT = 3;

    public static ArenaActionPacket deploy(int handIdx, int loc, int slot) { return new ArenaActionPacket(DEPLOY, handIdx, loc, slot); }
    public static ArenaActionPacket retract(int loc, int slot) { return new ArenaActionPacket(RETRACT, 0, loc, slot); }
    public static ArenaActionPacket endTurn() { return new ArenaActionPacket(END_TURN, 0, 0, 0); }
    public static ArenaActionPacket forfeit() { return new ArenaActionPacket(FORFEIT, 0, 0, 0); }

    public static void encode(ArenaActionPacket p, FriendlyByteBuf buf) {
        buf.writeVarInt(p.action);
        buf.writeVarInt(p.a);
        buf.writeVarInt(p.b);
        buf.writeVarInt(p.c + 1);
    }

    public static ArenaActionPacket decode(FriendlyByteBuf buf) {
        return new ArenaActionPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt() - 1);
    }

    public static void handle(ArenaActionPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sender = ctx.get().getSender();
        if (sender != null) ArenaService.handleAction(sender, p);
        ctx.get().setPacketHandled(true);
    }
}
