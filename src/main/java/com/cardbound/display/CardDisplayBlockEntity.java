package com.cardbound.display;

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

/**
 * Holds the cards on a display block. The WHOLE stack is stored (not a name or a texture), so the card keeps its provider data, grade and foil.
 * No item handler is exposed: hoppers and pipes cannot touch it. Purely cosmetic: nothing here ever affects a match.
 */
public class CardDisplayBlockEntity extends BlockEntity {
    public static final int MAX_SLOTS = 12;
    private final ItemStack[] items = new ItemStack[MAX_SLOTS];
    /** Dye colour (RGB) of a dyeable display such as the playmat; -1 = not dyed (the block uses its default colour). */
    private int color = -1;

    public CardDisplayBlockEntity(BlockPos pos, BlockState state) {
        super(DisplayItems.DISPLAY_BE.get(), pos, state);
        java.util.Arrays.fill(items, ItemStack.EMPTY);
    }

    public int color() { return color; }

    public void setColor(int rgb) {
        color = rgb < 0 ? -1 : rgb & 0xFFFFFF;
        sync();
    }

    /** How many cards are on it. */
    public int count() {
        int n = 0;
        for (ItemStack s : items) if (!s.isEmpty()) n++;
        return n;
    }

    /** How many cards this block can show (1 for the easel, 6 for a wall display, 12 for a stepped stand). */
    public int slots() {
        return getBlockState().getBlock() instanceof CardDisplayBlock b ? Math.min(MAX_SLOTS, b.slots()) : 1;
    }

    public ItemStack get(int slot) { return slot >= 0 && slot < MAX_SLOTS ? items[slot] : ItemStack.EMPTY; }

    /** Put one card in an empty slot. Returns false if the slot is taken or out of range. */
    public boolean put(int slot, ItemStack card) {
        if (slot < 0 || slot >= slots() || !items[slot].isEmpty() || card.isEmpty()) return false;
        items[slot] = card.copy();
        items[slot].setCount(1);
        sync();
        return true;
    }

    /** Remove and return the card in a slot (EMPTY if none). */
    public ItemStack take(int slot) {
        if (slot < 0 || slot >= MAX_SLOTS || items[slot].isEmpty()) return ItemStack.EMPTY;
        ItemStack s = items[slot];
        items[slot] = ItemStack.EMPTY;
        sync();
        return s;
    }

    public boolean isEmpty() {
        for (ItemStack s : items) if (!s.isEmpty()) return false;
        return true;
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (!items[i].isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, items[i]);
            items[i] = ItemStack.EMPTY;
        }
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    // ---------- saving and syncing ----------
    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag list = new ListTag();
        for (int i = 0; i < MAX_SLOTS; i++) {
            if (items[i].isEmpty()) continue;
            CompoundTag e = items[i].save(new CompoundTag());
            e.putByte("Slot", (byte) i);
            list.add(e);
        }
        tag.put("Cards", list);
        if (color >= 0) tag.putInt("Color", color);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        for (int i = 0; i < MAX_SLOTS; i++) items[i] = ItemStack.EMPTY;
        color = tag.contains("Color", Tag.TAG_ANY_NUMERIC) ? tag.getInt("Color") : -1;
        ListTag list = tag.getList("Cards", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            int slot = e.getByte("Slot");
            if (slot >= 0 && slot < MAX_SLOTS) items[slot] = ItemStack.of(e);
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
