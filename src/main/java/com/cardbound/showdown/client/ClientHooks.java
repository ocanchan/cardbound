package com.cardbound.showdown.client;

import com.cardbound.showdown.net.ShowdownRoundOpenPacket;
import com.cardbound.showdown.net.ShowdownRoundResultPacket;
import com.cardbound.showdown.table.client.TableClient;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Only ever loaded on the client (called via DistExecutor). */
public final class ClientHooks {
    private ClientHooks() {}

    /** A battle round begins: the card selection screen for it (replaces the previous round's screens). */
    public static void openRound(ShowdownRoundOpenPacket p) {
        if (TableClient.bound) { TableClient.onRoundOpen(p); return; }          // played on the playmats in the world
        Minecraft.getInstance().setScreen(new ShowdownSelectScreen(p));
    }

    public static void lineupStatus(boolean opponentLocked) {
        if (TableClient.bound) { TableClient.onOpponentLocked(opponentLocked); return; }
        if (Minecraft.getInstance().screen instanceof ShowdownSelectScreen s) s.setOpponentLocked(opponentLocked);
    }

    /** The duel ended without a result (cancelled, opponent left): close the selection screen and say why. */
    public static void closeLineup(String message) {
        if (TableClient.bound) { TableClient.onClose(message); return; }
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof ShowdownSelectScreen s) s.closeFromServer();
        if (mc.player != null && !message.isEmpty()) mc.player.displayClientMessage(Component.literal(message), false);
    }

    public static void openRoundResult(ShowdownRoundResultPacket p) {
        if (TableClient.bound) { TableClient.onResult(p); return; }
        Minecraft.getInstance().setScreen(new ShowdownRevealScreen(p));
    }
}
