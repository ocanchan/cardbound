package com.cardbound.furniture;

import com.cardbound.storage.BinderItem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.Arrays;

/**
 * The binder lying open on a lectern, and the spread it is open at (two pages, 18 sleeves). The whole binder stack is stored, so its cards,
 * dye and set are kept. {@link #spreadCards()} is the 18 stacks of the open spread, rebuilt only when the binder or the spread changes
 * (the renderer reads it every frame).
 */
public class BinderLecternBlockEntity extends BlockEntity {
    public static final int PER_SPREAD = 18;
    private ItemStack binder = ItemStack.EMPTY;
    private int spread;
    private final ItemStack[] cards = new ItemStack[PER_SPREAD];

    public BinderLecternBlockEntity(BlockPos pos, BlockState state) {
        super(FurnitureItems.LECTERN_BE.get(), pos, state);
        Arrays.fill(cards, ItemStack.EMPTY);
    }

    // client only: a page turn in progress (the spread we came from and its cards, kept so the leaf can carry them)
    public static final float FLIP_MS = 550f;
    private int animFrom = -1;
    private long animStart;
    private ItemStack[] animCards;

    /** 0..1 while a page is turning, -1 when the book is still. */
    public float flipProgress() {
        if (animFrom < 0) return -1f;
        float t = (Util.getMillis() - animStart) / FLIP_MS;
        if (t >= 1f) { animFrom = -1; animCards = null; return -1f; }
        return t;
    }

    public int flipFrom() { return animFrom; }

    /** The 18 stacks of a spread during a page turn: the spread we left (kept) or the one we are on. */
    public ItemStack[] cardsOfSpread(int s) { return s == animFrom && animCards != null ? animCards : cards; }

    public ItemStack binder() { return binder; }
    public boolean hasBinder() { return !binder.isEmpty(); }
    public int spread() { return spread; }

    /** How many spreads the binder has (its pages, two to a spread). */
    public int spreads() {
        if (!(binder.getItem() instanceof BinderItem b)) return 1;
        return Math.max(1, (b.pages(binder) * BinderItem.SLEEVES_PER_PAGE + PER_SPREAD - 1) / PER_SPREAD);
    }

    /** The 18 stacks of the open spread: slots 0..8 the left page, 9..17 the right page. Empty stacks for empty sleeves. */
    public ItemStack[] spreadCards() { return cards; }

    public boolean put(ItemStack b) {
        if (hasBinder() || !(b.getItem() instanceof BinderItem)) return false;
        binder = b.copy();
        binder.setCount(1);
        spread = 0;
        rebuild();
        sync();
        return true;
    }

    public ItemStack take() {
        ItemStack s = binder;
        binder = ItemStack.EMPTY;
        spread = 0;
        rebuild();
        sync();
        return s;
    }

    /** Turns to a spread (clamped). Returns true if it moved. */
    public boolean turnTo(int target) {
        int t = Mth.clamp(target, 0, spreads() - 1);
        if (t == spread) return false;
        spread = t;
        rebuild();
        sync();
        return true;
    }

    public void dropContents(Level level, BlockPos pos) {
        if (!binder.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, binder);
        binder = ItemStack.EMPTY;
    }

    private void rebuild() {
        Arrays.fill(cards, ItemStack.EMPTY);
        if (binder.isEmpty() || binder.getTag() == null) return;
        ListTag list = binder.getTag().getList("Items", Tag.TAG_COMPOUND);
        int from = spread * PER_SPREAD;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            int slot = (c.getByte("Slot") & 255) | (c.getShort("SlotHi") << 8);      // the same layout as ItemBackedContainer
            if (slot >= from && slot < from + PER_SPREAD) cards[slot - from] = ItemStack.of(c);
        }
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!binder.isEmpty()) tag.put("Binder", binder.save(new CompoundTag()));
        tag.putInt("Spread", spread);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        int oldSpread = spread;
        ItemStack[] oldCards = cards.clone();
        boolean had = !binder.isEmpty();
        binder = tag.contains("Binder", Tag.TAG_COMPOUND) ? ItemStack.of(tag.getCompound("Binder")) : ItemStack.EMPTY;
        spread = Math.max(0, tag.getInt("Spread"));
        rebuild();
        if (level != null && level.isClientSide && had && !binder.isEmpty() && Math.abs(spread - oldSpread) == 1) {
            animFrom = oldSpread;
            animCards = oldCards;
            animStart = Util.getMillis();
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
