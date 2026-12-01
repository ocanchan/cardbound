package com.cardbound.showdown.net;

import com.cardbound.showdown.core.Location;
import net.minecraft.network.FriendlyByteBuf;

/** A location as the client displays it: name, effect text and VP per clash. Display data only; the server applies the effect. */
public record LocationView(String id, String name, String description, int vpPerClash) {
    public static LocationView of(Location l) { return new LocationView(l.id(), l.name(), l.description(), l.vpPerClash()); }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(id, 96);
        buf.writeUtf(name, 64);
        buf.writeUtf(description, 200);
        buf.writeVarInt(vpPerClash);
    }

    public static LocationView read(FriendlyByteBuf buf) {
        return new LocationView(buf.readUtf(96), buf.readUtf(64), buf.readUtf(200), buf.readVarInt());
    }
}
