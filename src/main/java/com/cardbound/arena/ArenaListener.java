package com.cardbound.arena;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Callbacks for a game mode that started a match with {@link ArenaService#start}. PUBLIC API, server side.
 * The players are {@code null} if they have left the server by then.
 */
public interface ArenaListener {
    /** The match ran to the end. {@code match.result} holds the winner; both players already got the final board. */
    default void onFinished(MinecraftServer server, @Nullable ServerPlayer a, @Nullable ServerPlayer b, ArenaMatch match) {}

    /** The match ended early (forfeit, a player left, {@link ArenaService#cancel}). Both players were already told {@code reason}. */
    default void onCancelled(MinecraftServer server, @Nullable ServerPlayer a, @Nullable ServerPlayer b, String reason) {}
}
