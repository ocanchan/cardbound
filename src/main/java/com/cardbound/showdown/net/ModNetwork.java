package com.cardbound.showdown.net;

import com.cardbound.showdown.Showdown;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    /** Bump whenever a packet changes shape (last change: 0.4.1, the pack reveal packet moved to the Cardbound framework). Mismatched client/server versions are then refused at login instead of failing while decoding. */
    private static final String PROTOCOL = "0.5.0";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(Showdown.MOD_ID, "showdown"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(PROTOCOL))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(PROTOCOL))
            .simpleChannel();

    private ModNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(ShowdownRoundOpenPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShowdownRoundOpenPacket::encode).decoder(ShowdownRoundOpenPacket::decode)
                .consumerMainThread(ShowdownRoundOpenPacket::handle).add();
        CHANNEL.messageBuilder(ShowdownStatusPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShowdownStatusPacket::encode).decoder(ShowdownStatusPacket::decode)
                .consumerMainThread(ShowdownStatusPacket::handle).add();
        CHANNEL.messageBuilder(ShowdownRoundResultPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShowdownRoundResultPacket::encode).decoder(ShowdownRoundResultPacket::decode)
                .consumerMainThread(ShowdownRoundResultPacket::handle).add();
        CHANNEL.messageBuilder(ShowdownClosePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShowdownClosePacket::encode).decoder(ShowdownClosePacket::decode)
                .consumerMainThread(ShowdownClosePacket::handle).add();
        CHANNEL.messageBuilder(ShowdownSelectPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ShowdownSelectPacket::encode).decoder(ShowdownSelectPacket::decode)
                .consumerMainThread(ShowdownSelectPacket::handle).add();
    }

    /** True if this player's client has the addon installed. */
    public static boolean hasAddon(ServerPlayer p) {
        return CHANNEL.isRemotePresent(p.connection.connection);
    }

    public static void sendTo(ServerPlayer p, Object msg) {
        if (hasAddon(p)) CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }
}
