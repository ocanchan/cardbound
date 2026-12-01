package com.cardbound.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.Arrays;

/** The binders standing in a binder shelf: {@value #SLOTS} slots, one whole binder stack each (cards inside are kept). No item handler: hoppers cannot touch it. */
public class BinderShelfBlockEntity extends BlockEntity {
    public static final int SLOTS = 4;
    private final ItemStack[] binders = new ItemStack[SLOTS];

    public BinderShelfBlockEntity(BlockPos pos, BlockState state) {
        super(FurnitureItems.SHELF_BE.get(), pos, state);
        Arrays.fill(binders, ItemStack.EMPTY);
    }

    public ItemStack get(int slot) { return slot >= 0 && slot < SLOTS ? binders[slot] : ItemStack.EMPTY; }

    /** The first empty slot, or -1 if the shelf is full. */
    public int firstEmpty() {
        for (int i = 0; i < SLOTS; i++) if (binders[i].isEmpty()) return i;
        return -1;
    }

    public boolean isEmpty() {
        for (ItemStack s : binders) if (!s.isEmpty()) return false;
        return true;
    }

    /** Puts one binder in an empty slot. */
    public boolean put(int slot, ItemStack binder) {
        if (slot < 0 || slot >= SLOTS || !binders[slot].isEmpty() || binder.isEmpty()) return false;
        binders[slot] = binder.copy();
        binders[slot].setCount(1);
        sync();
        return true;
    }

    public ItemStack take(int slot) {
        if (slot < 0 || slot >= SLOTS || binders[slot].isEmpty()) return ItemStack.EMPTY;
        ItemStack s = binders[slot];
        binders[slot] = ItemStack.EMPTY;
        sync();
        return s;
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < SLOTS; i++) {
            if (!binders[i].isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, binders[i]);
            binders[i] = ItemStack.EMPTY;
        }
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag list = new ListTag();
        for (int i = 0; i < SLOTS; i++) {
            if (binders[i].isEmpty()) continue;
            CompoundTag e = binders[i].save(new CompoundTag());
            e.putByte("Slot", (byte) i);
            list.add(e);
        }
        tag.put("Binders", list);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        Arrays.fill(binders, ItemStack.EMPTY);
        ListTag list = tag.getList("Binders", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            int slot = e.getByte("Slot");
            if (slot >= 0 && slot < SLOTS) binders[slot] = ItemStack.of(e);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = new CompoundTag();
        saveAdditional(t);
        return t;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
