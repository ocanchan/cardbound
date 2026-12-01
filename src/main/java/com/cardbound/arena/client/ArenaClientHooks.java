package com.cardbound.arena.client;

import com.cardbound.arena.net.ArenaSyncPacket;
import net.minecraft.client.Minecraft;

/** Only ever loaded on the client (called via DistExecutor). */
public final class ArenaClientHooks {
    private ArenaClientHooks() {}

    /** Opens the arena on the first sync, then just feeds it updates. */
    public static void arenaSync(ArenaSyncPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ArenaScreen screen) screen.update(p);
        else if (p.phase() != 2) mc.setScreen(new ArenaScreen(p));
    }
}
