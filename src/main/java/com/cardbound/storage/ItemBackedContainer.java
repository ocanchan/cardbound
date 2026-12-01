package com.cardbound.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/**
 * A container saved into an item's NBT as an {@code Items} list ({@code Slot} byte + the stack, the same layout a chest uses),
 * so anything that reads a deck box (duels) just reads that list. Sets {@code full} = 1 when every slot is filled.
 */
public final class ItemBackedContainer extends SimpleContainer {
    private final ItemStack owner;
    private final boolean markFull;
    private final int fullSlots;                    // "full" means these first slots are all filled (a deck box: its 16 card slots, not its location slots)
    private boolean loading = true;

    public ItemBackedContainer(ItemStack owner, int size, boolean markFull) {
        this(owner, size, markFull, size);
    }

    public ItemBackedContainer(ItemStack owner, int size, boolean markFull, int fullSlots) {
        super(size);
        this.owner = owner;
        this.markFull = markFull;
        this.fullSlots = Math.min(fullSlots, size);
        CompoundTag t = owner.getTag();
        if (t != null) {
            ListTag list = t.getList("Items", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag c = list.getCompound(i);
                int slot = slotOf(c);
                if (slot < size) super.setItem(slot, ItemStack.of(c));
            }
        }
        loading = false;
    }

    private static int slotOf(CompoundTag c) { return (c.getByte("Slot") & 255) | (c.getShort("SlotHi") << 8); }

    /** How many slots the items saved in this stack need (highest slot + 1), so a container is never made smaller than what it holds. */
    public static int slotsNeeded(ItemStack owner) {
        CompoundTag t = owner.getTag();
        if (t == null) return 0;
        ListTag list = t.getList("Items", Tag.TAG_COMPOUND);
        int max = 0;
        for (int i = 0; i < list.size(); i++) max = Math.max(max, slotOf(list.getCompound(i)) + 1);
        return max;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (loading) return;
        ListTag list = new ListTag();
        int filled = 0;
        for (int i = 0; i < getContainerSize(); i++) {
            ItemStack s = getItem(i);
            if (s.isEmpty()) continue;
            CompoundTag c = new CompoundTag();
            c.putByte("Slot", (byte) i);
            if (i > 255) c.putShort("SlotHi", (short) (i >> 8));      // binders can be longer than a chest: the high bits go in a second tag
            s.save(c);
            list.add(c);
            if (i < fullSlots) filled++;
        }
        if (list.isEmpty()) owner.removeTagKey("Items"); else owner.getOrCreateTag().put("Items", list);
        if (markFull) {
            if (filled >= fullSlots) owner.getOrCreateTag().putInt("full", 1); else owner.removeTagKey("full");
        }
    }
}
