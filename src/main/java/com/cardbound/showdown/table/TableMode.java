package com.cardbound.showdown.table;

import com.cardbound.display.PlaymatBlock;
import com.cardbound.showdown.net.ModNetwork;
import com.cardbound.showdown.table.net.TableNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server side of table mode: tells the players' clients which playmats a Showdown match is played on, so they draw the match
 * in the world instead of opening the lineup and reveal screens. The match itself is still run only by ShowdownService.
 */
@Mod.EventBusSubscriber(modid = "cardbound", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TableMode {
    public static final int ANIM_STOP = 0, ANIM_HOLD = 1, ANIM_PLACE = 2;

    private static final Set<UUID> BOUND = ConcurrentHashMap.newKeySet();

    private TableMode() {}

    /** The direction a player looks across a Cardbound playmat half (its FACING), or null if there is no mat there. */
    @Nullable
    public static Direction facingOf(net.minecraft.world.level.Level level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        return st.getBlock() instanceof PlaymatBlock ? st.getValue(PlaymatBlock.FACING) : null;
    }

    /**
     * Call BEFORE ShowdownService.start / startVsBot so the client knows about the table before the first round opens.
     * {@code b} is null for a practice match against the bot; then {@code matB} is where the bot's half would be and
     * {@code virtualB} says there is no block there.
     */
    public static void onMatchStart(ServerPlayer a, @Nullable ServerPlayer b, BlockPos matA, BlockPos matB, boolean virtualB) {
        Direction fa = facingOf(a.level(), matA);
        if (fa == null) fa = Direction.getNearest(matB.getX() - matA.getX(), 0, matB.getZ() - matA.getZ());
        send(a, new TableNetwork.Bind(true, matA, matB, virtualB, fa.getStepX(), fa.getStepZ()));
        BOUND.add(a.getUUID());
        broadcast(a, ANIM_HOLD);
        if (b != null) {
            Direction fb = facingOf(b.level(), matB);
            if (fb == null) fb = fa.getOpposite();
            send(b, new TableNetwork.Bind(true, matB, matA, false, fb.getStepX(), fb.getStepZ()));
            BOUND.add(b.getUUID());
            broadcast(b, ANIM_HOLD);
        }
    }

    /** The match is over or cancelled (null players are skipped). */
    public static void onMatchEnd(MinecraftServer server, UUID a, UUID b) {
        end(server.getPlayerList().getPlayer(a), a);
        end(server.getPlayerList().getPlayer(b), b);
    }

    private static void end(@Nullable ServerPlayer p, UUID id) {
        BOUND.remove(id);
        if (p == null) return;
        send(p, new TableNetwork.Bind(false, BlockPos.ZERO, BlockPos.ZERO, false, 0, 1));
        broadcast(p, ANIM_STOP);
    }

    /** A bound player asks to play an animation; everyone who sees them gets it. */
    public static void relayAnimation(@Nullable ServerPlayer sender, int anim) {
        if (sender == null || !BOUND.contains(sender.getUUID())) return;
        if (anim < ANIM_STOP || anim > ANIM_PLACE) return;
        TableNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> sender),
                new TableNetwork.Anim(sender.getUUID(), anim));
    }

    private static void broadcast(ServerPlayer p, int anim) {
        TableNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p),
                new TableNetwork.Anim(p.getUUID(), anim));
    }

    private static void send(ServerPlayer p, Object msg) {
        if (ModNetwork.hasAddon(p)) TableNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        BOUND.remove(e.getEntity().getUUID());
    }
}
