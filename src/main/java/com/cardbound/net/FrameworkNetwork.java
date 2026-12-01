package com.cardbound.net;

import com.cardbound.Cardbound;
import com.cardbound.arena.net.ArenaActionPacket;
import com.cardbound.arena.net.ArenaSyncPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class FrameworkNetwork {
    /** Bump whenever a packet changes shape. Mismatched client/server versions are then refused at login instead of failing while decoding. */
    private static final String PROTOCOL = "4";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(Cardbound.MOD_ID, "main"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(PROTOCOL::equals)
            .serverAcceptedVersions(PROTOCOL::equals)
            .simpleChannel();

    private FrameworkNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(DataSyncPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DataSyncPacket::encode).decoder(DataSyncPacket::decode)
                .consumerMainThread(DataSyncPacket::handle).add();
        CHANNEL.messageBuilder(ArenaSyncPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ArenaSyncPacket::encode).decoder(ArenaSyncPacket::decode)
                .consumerMainThread(ArenaSyncPacket::handle).add();
        CHANNEL.messageBuilder(ArenaActionPacket.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ArenaActionPacket::encode).decoder(ArenaActionPacket::decode)
                .consumerMainThread(ArenaActionPacket::handle).add();
        CHANNEL.messageBuilder(PackRevealPacket.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(PackRevealPacket::encode).decoder(PackRevealPacket::decode)
                .consumerMainThread(PackRevealPacket::handle).add();
    }

    public static void sendTo(ServerPlayer p, Object msg) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }
}
