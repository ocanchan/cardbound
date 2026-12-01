package com.cardbound.showdown.table.net;

import com.cardbound.showdown.table.TableMode;
import com.cardbound.showdown.table.client.TableClient;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;
import java.util.function.Supplier;

/** The small channel of table mode: which playmats a match is played on, and player animations. Gameplay stays on ModNetwork. */
public final class TableNetwork {
    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation("cardbound", "table"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(PROTOCOL))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(PROTOCOL))
            .simpleChannel();
    private static boolean registered;

    private TableNetwork() {}

    /** Call once from the mod constructor, next to ModNetwork.register(). */
    public static void register() {
        if (registered) return;
        registered = true;
        int id = 0;
        CHANNEL.messageBuilder(Bind.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Bind::encode).decoder(Bind::decode).consumerMainThread(Bind::handle).add();
        CHANNEL.messageBuilder(Anim.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(Anim::encode).decoder(Anim::decode).consumerMainThread(Anim::handle).add();
        CHANNEL.messageBuilder(AnimRequest.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AnimRequest::encode).decoder(AnimRequest::decode).consumerMainThread(AnimRequest::handle).add();
    }

    /**
     * Server to client: this match is played on the playmats at {@code mat} (yours) and {@code oppMat} (the opponent's half).
     * (fx, fz) is the horizontal direction from you toward the opponent. {@code virtualOpp}: there is no second mat block
     * (practice bot); the opponent's half is drawn where it would be.
     */
    public record Bind(boolean bound, BlockPos mat, BlockPos oppMat, boolean virtualOpp, int fx, int fz) {
        static void encode(Bind m, FriendlyByteBuf b) {
            b.writeBoolean(m.bound);
            b.writeBlockPos(m.mat);
            b.writeBlockPos(m.oppMat);
            b.writeBoolean(m.virtualOpp);
            b.writeVarInt(m.fx + 1);
            b.writeVarInt(m.fz + 1);
        }

        static Bind decode(FriendlyByteBuf b) {
            return new Bind(b.readBoolean(), b.readBlockPos(), b.readBlockPos(), b.readBoolean(), b.readVarInt() - 1, b.readVarInt() - 1);
        }

        static void handle(Bind m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TableClient.onBind(m.bound, m.mat, m.oppMat, m.virtualOpp, m.fx, m.fz));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Server to client: play an animation on another player. */
    public record Anim(UUID player, int anim) {
        static void encode(Anim m, FriendlyByteBuf b) {
            b.writeUUID(m.player);
            b.writeVarInt(m.anim);
        }

        static Anim decode(FriendlyByteBuf b) {
            return new Anim(b.readUUID(), b.readVarInt());
        }

        static void handle(Anim m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TableClient.onAnim(m.player, m.anim));
            ctx.get().setPacketHandled(true);
        }
    }

    /** Client to server: I am playing an animation, tell the others. */
    public record AnimRequest(int anim) {
        static void encode(AnimRequest m, FriendlyByteBuf b) {
            b.writeVarInt(m.anim);
        }

        static AnimRequest decode(FriendlyByteBuf b) {
            return new AnimRequest(b.readVarInt());
        }

        static void handle(AnimRequest m, Supplier<NetworkEvent.Context> ctx) {
            TableMode.relayAnimation(ctx.get().getSender(), m.anim);
            ctx.get().setPacketHandled(true);
        }
    }
}
