package com.cardbound.slab;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Per-world counter for slab cert numbers (8 digits, never reused). */
public final class SlabData extends SavedData {
    private static final String NAME = "cardbound_slabs";
    private static final long CERT_BASE = 50_000_000L;
    private long issued;

    public static SlabData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(SlabData::load, SlabData::new, NAME);
    }

    static SlabData load(CompoundTag tag) {
        SlabData d = new SlabData();
        d.issued = tag.getLong("Issued");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("Issued", issued);
        return tag;
    }

    synchronized long next() {
        issued++;
        setDirty();
        return CERT_BASE + issued;
    }
}
