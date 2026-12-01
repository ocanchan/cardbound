package com.cardbound.slab.station;

import com.cardbound.slab.SlabCreatedEvent;
import com.cardbound.card.CardMeta;
import com.cardbound.slab.SlabConfig;
import com.cardbound.slab.SlabGrade;
import com.cardbound.slab.SlabItems;
import com.cardbound.slab.Slabs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The Grading Station's state: the card being graded, the progress, and the finished slabs stacked on the output pad. One card at a time.
 * The grade is rolled at random when the grading finishes.
 * It has no inventory and exposes no item handler, so hoppers and pipes cannot touch it. Progress is counted on both sides (the client
 * only to draw it) and the state is synced when it changes.
 *
 * <p>The machine is a wooden table two blocks wide and this block entity lives in the MAIN block (the left one, seen from the front). The card is
 * laid in the centering well of the slab on its top and a green hologram sweeps back and forth over it; the finished slab is carried to the pad
 * on the EXTENSION block (the right one) and waits there.
 * Grading is a four-stage ritual (corners, edges, surface, centering), each a quarter of the sealing time. The stage boundaries
 * chime, spark and tell the owner on the action bar; the renderer draws each stage differently. When the last stage ends the slab is
 * revealed with a fanfare that depends on the tier. The rules (costs, times, config, API) are unchanged.
 */
public class GradingStationBlockEntity extends BlockEntity {
    private ItemStack card = ItemStack.EMPTY;
    /** Finished slabs lying on the output pad, bottom first. */
    private final List<ItemStack> outs = new ArrayList<>();
    /** The most slabs the output pad holds. */
    public static final int MAX_OUTPUT = 8;
    /** Inspection stages per grading: corners, edges, surface, centering. The renderer draws the same four. */
    public static final int STAGES = 4;

    private int progress, total, grade;
    /** Game time when the slab was revealed (0 = unknown / old save); the renderer animates the reveal from it. */
    private long doneAt;
    @Nullable private UUID owner;

    public GradingStationBlockEntity(BlockPos pos, BlockState state) { super(SlabItems.STATION_BE.get(), pos, state); }

    // ---------- what the renderer reads ----------
    public boolean isWorking() { return !card.isEmpty() && total > 0; }
    public boolean hasOutput() { return !outs.isEmpty(); }
    public ItemStack card() { return card; }
    /** The slab on top of the stack, or EMPTY. */
    public ItemStack output() { return outs.isEmpty() ? ItemStack.EMPTY : outs.get(outs.size() - 1); }
    /** Every slab on the pad, bottom first (do not change it). */
    public List<ItemStack> outputs() { return outs; }
    public int grade() { return grade; }
    public long doneAt() { return doneAt; }
    /** Total grading ticks (0 when idle). */
    public int total() { return total; }
    /** Ticks the card takes to be laid in the well at the start of a grading (shorter for very short gradings). */
    public static final int INSERT_TICKS = 40;
    public int insertTicks() { return Math.max(4, Math.min(INSERT_TICKS, (int) (total * 0.3f))); }
    /** Stage being inspected right now: 0 corners, 1 edges, 2 surface, 3 centering (STAGES once everything is done). */
    public int stage() { return stageOf(progress); }
    private int stageOf(int p) { return total <= 0 ? 0 : (int) Math.min(STAGES, (long) p * STAGES / total); }
    /** 0..1, smoothed with the partial tick. */
    public float fraction(float partial) { return total <= 0 ? 0f : Math.min(1f, (progress + partial) / total); }

    // ---------- using it ----------
    void interact(ServerPlayer p, InteractionHand hand, boolean onPad) {
        ServerLevel level = p.serverLevel();
        if (onPad && !outs.isEmpty()) {                                    // looking at the output pad: take the top slab
            ItemStack slab = outs.remove(outs.size() - 1);
            doneAt = 0;                                                    // the slab underneath stays where it lies
            if (!p.getInventory().add(slab)) p.drop(slab, false);
            level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.8f, 1.0f);
            sync();
            return;
        }
        ItemStack held = p.getItemInHand(hand);
        if (!Slabs.canGrade(held)) return;
        if (isWorking()) { deny(level); return; }
        if (outs.size() >= MAX_OUTPUT) {
            p.displayClientMessage(Component.translatable("message.cardbound.station.full"), true);
            deny(level);
            return;
        }
        Item feeItem = SlabConfig.submitItem();
        int need = SlabConfig.SUBMIT_COUNT.get();
        Item caseItem = SlabItems.SLAB_CASE.get();
        boolean free = p.getAbilities().instabuild;
        Inventory inv = p.getInventory();
        if (!free && (count(inv, caseItem) < 1 || count(inv, feeItem) < need)) {
            p.displayClientMessage(Component.translatable("message.cardbound.station.needs",
                    caseItem.getDescription(), Component.literal(need + "x ").append(feeItem.getDescription())), true);
            deny(level);
            return;
        }
        ItemStack submitted = held.copy();                                 // copy first: the fee could empty the same hand
        submitted.setCount(1);
        held.shrink(1);
        if (!free) { remove(inv, caseItem, 1); remove(inv, feeItem, need); }
        card = submitted;
        grade = SlabGrade.NONE;                                            // nobody knows it yet: rolled when grading finishes
        progress = 0;
        total = Math.max(20, (int) (SlabConfig.GRADING_SECONDS.get() * 20 * SlabConfig.TIME_MULTIPLIER.get()));
        owner = p.getUUID();
        setLit(true);
        level.playSound(null, worldPosition, SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS, 1.0f, 0.7f);
        level.playSound(null, worldPosition, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 0.8f, 0.9f);
        p.displayClientMessage(Component.translatable("message.cardbound.station.start", Math.max(1, total / 20)), true);
        sync();
    }

    private void deny(ServerLevel level) {
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.get(), SoundSource.BLOCKS, 0.6f, 0.6f);
    }

    private static int count(Inventory inv, Item item) {
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }

    private static void remove(Inventory inv, Item item, int n) {
        for (int i = 0; i < inv.getContainerSize() && n > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(item)) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
    }

    // ---------- ticking (both sides) ----------
    public static void tick(Level level, BlockPos pos, BlockState state, GradingStationBlockEntity be) {
        if (!be.isWorking()) return;
        int before = be.stageOf(be.progress);
        be.progress++;
        if (level.isClientSide) return;
        ServerLevel sl = (ServerLevel) level;
        if (be.progress % 20 == 0) {
            sl.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.3);
            be.setChanged();
        }
        if (be.progress == be.insertTicks()) {   // the card has settled in the well
            sl.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7f, 1.4f);
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 4, 0.2, 0.2, 0.2, 0.0);
        }
        int after = be.stageOf(be.progress);
        if (after > before && after < STAGES) be.stageDone(sl, after);
        if (be.progress >= be.total) be.finish(sl);
    }

    /** A stage (1 = corners .. 3 = surface) just finished: a rising chime, a burst of sparks and a line on the owner's action bar. */
    private void stageDone(ServerLevel sl, int n) {
        sl.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9f, 0.6f + 0.25f * n);
        sl.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.5f, 0.8f + 0.2f * n);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5, 8 + 4 * n, 0.3, 0.3, 0.3, 0.05);
        ServerPlayer who = nearbyOwner(sl);
        if (who != null) who.displayClientMessage(Component.translatable("message.cardbound.station.stage." + n), true);
    }

    @Nullable
    private ServerPlayer nearbyOwner(ServerLevel sl) {
        ServerPlayer who = owner == null ? null : sl.getServer().getPlayerList().getPlayer(owner);
        if (who == null || who.serverLevel() != sl) return null;
        return who.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 24 * 24 ? who : null;
    }

    private void finish(ServerLevel sl) {
        int g = grade > SlabGrade.NONE ? grade : SlabGrade.roll(sl.random);   // (a grading saved by an older version keeps its grade)
        CardMeta.setGrade(card, g);
        ItemStack slab = Slabs.create(sl, card);
        ItemStack graded = card;
        card = ItemStack.EMPTY;
        grade = g;
        outs.add(slab);
        progress = 0;
        total = 0;
        doneAt = sl.getGameTime();
        setLit(false);
        ServerPlayer who = owner == null ? null : sl.getServer().getPlayerList().getPlayer(owner);
        MinecraftForge.EVENT_BUS.post(new SlabCreatedEvent(who, slab, graded, g));
        fanfare(sl, g);
        ServerPlayer near = nearbyOwner(sl);
        if (near != null) {
            near.displayClientMessage(Component.translatable("message.cardbound.station.done",
                    Component.literal(SlabGrade.name(g)).withStyle(Style.EMPTY.withColor(SlabGrade.color(g))),
                    String.format("%08d", Slabs.cert(slab))), true);
        }
        sync();
    }

    /** The reveal: every tier gets a bigger moment than the one below it. */
    private void fanfare(ServerLevel sl, int g) {
        double[] pad = padCentre();
        double x = pad[0], y = pad[1], z = pad[2];
        sl.playSound(null, worldPosition, SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS, 1.0f, 1.2f);
        sl.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0f, 1.6f);
        switch (g) {
            case SlabGrade.COPPER -> {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 16, 0.3, 0.3, 0.3, 0.08);
                sl.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.35f, 1.7f);
            }
            case SlabGrade.GOLD -> {
                sl.sendParticles(ParticleTypes.FIREWORK, x, y, z, 22, 0.25, 0.25, 0.25, 0.06);
                sl.sendParticles(ParticleTypes.END_ROD, x, y, z, 10, 0.25, 0.25, 0.25, 0.04);
                sl.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6f, 1.1f);
            }
            case SlabGrade.DIAMOND -> {
                sl.sendParticles(ParticleTypes.END_ROD, x, y, z, 34, 0.3, 0.3, 0.3, 0.07);
                sl.sendParticles(ParticleTypes.GLOW, x, y, z, 14, 0.4, 0.3, 0.4, 0.05);
                sl.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.7f, 1.4f);
            }
            default -> {
                sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, y, z, 40, 0.35, 0.35, 0.35, 0.25);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y - 0.2, z, 18, 0.3, 0.1, 0.3, 0.05);
                sl.sendParticles(ParticleTypes.END_ROD, x, y, z, 24, 0.3, 0.3, 0.3, 0.08);
                sl.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8f, 0.8f);
                sl.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 0.8f, 1.2f);
            }
        }
    }

    /** Lights (or darkens) both blocks of the table. */
    private void setLit(boolean lit) {
        if (level == null) return;
        BlockState st = level.getBlockState(worldPosition);
        if (st.hasProperty(GradingStationBlock.LIT)) level.setBlock(worldPosition, st.setValue(GradingStationBlock.LIT, lit), 3);
        if (!st.hasProperty(GradingStationBlock.FACING)) return;
        BlockPos ext = GradingStationBlock.extensionPos(st, worldPosition);
        BlockState es = level.getBlockState(ext);
        if (es.is(st.getBlock()) && es.getValue(GradingStationBlock.PART) == GradingStationBlock.Part.EXTENSION) {
            level.setBlock(ext, es.setValue(GradingStationBlock.LIT, lit), 3);
        }
    }

    /** Middle of the output pad (the extension block), where the finished slab waits. */
    private double[] padCentre() {
        BlockState st = getBlockState();
        BlockPos at = st.hasProperty(GradingStationBlock.FACING) ? GradingStationBlock.extensionPos(st, worldPosition) : worldPosition;
        return new double[] { at.getX() + 0.5, at.getY() + 1.15, at.getZ() + 0.5 };
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public void dropContents(Level level, BlockPos pos) {
        if (!card.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, card);
        for (ItemStack s : outs) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
    }

    // ---------- saving and syncing ----------
    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!card.isEmpty()) tag.put("Card", card.save(new CompoundTag()));
        ListTag list = new ListTag();
        for (ItemStack s : outs) list.add(s.save(new CompoundTag()));
        tag.put("Outs", list);
        tag.putInt("Progress", progress);
        tag.putInt("Total", total);
        tag.putInt("Grade", grade);
        tag.putLong("DoneAt", doneAt);
        if (owner != null) tag.putUUID("Owner", owner);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        card = tag.contains("Card", 10) ? ItemStack.of(tag.getCompound("Card")) : ItemStack.EMPTY;
        outs.clear();
        if (tag.contains("Out", 10)) outs.add(ItemStack.of(tag.getCompound("Out")));   // the single slab of an older save
        ListTag list = tag.getList("Outs", 10);
        for (int i = 0; i < list.size(); i++) outs.add(ItemStack.of(list.getCompound(i)));
        outs.removeIf(ItemStack::isEmpty);
        progress = tag.getInt("Progress");
        total = tag.getInt("Total");
        grade = tag.getInt("Grade");
        doneAt = tag.getLong("DoneAt");
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
    }

    /** The finishing ring spreads past the edges of the table and the hologram stands above it, so the culling box must cover them. */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition.getX() - 1, worldPosition.getY(), worldPosition.getZ() - 1,
                worldPosition.getX() + 2, worldPosition.getY() + 1.6, worldPosition.getZ() + 2);
    }

    @Override
    public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
