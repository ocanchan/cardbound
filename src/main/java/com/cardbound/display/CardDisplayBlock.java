package com.cardbound.display;

import com.cardbound.card.CardProviders;
import com.cardbound.slab.Slabs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Base of the card display blocks. A block only says WHERE its cards go ({@link #positions}) and which way they face ({@link #front});
 * the block entity stores the stacks and {@link com.cardbound.display.client.CardDisplayRenderer} draws them.
 * Right-click with a card (any provider) or a graded slab to put it on, with an empty hand to take it back, with another card to swap.
 * The slot is the one nearest to where you click.
 */
public abstract class CardDisplayBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    protected CardDisplayBlock(BlockBehaviour.Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    // ---------- what a display block says about itself ----------
    /** Where each card's centre is, in block space (0..1), one entry per slot. Slot i is entry i. */
    public abstract List<Vec3> positions(BlockState state);

    /** The side the cards face (towards the viewer). */
    public abstract Direction front(BlockState state);

    protected abstract VoxelShape shapeFor(BlockState state);

    /** Card size on the block (1.0 = the size of a card in an item frame). */
    public float cardScale() { return 0.5f; }

    /** Degrees the cards lean back from upright (0 = flat against the face). */
    public float cardTilt() { return 0f; }

    /** True when the cards lie flat, face up, on top of the block (a playmat) instead of standing against a face. */
    public boolean cardFlat() { return false; }

    /** Extra turn in degrees about the vertical axis for one slot (flat cards only), e.g. 90 for a card lying sideways. */
    public float cardSpin(BlockState state, int slot) { return 0f; }

    /** How much the height of a click counts when picking the slot: 0 = look only at the floor plan (stands), 1 = wall grids. */
    protected double heightWeight() { return 0; }

    /** How many cards fit. */
    public int slots() { return positions(defaultBlockState()).size(); }

    /** Anything the framework treats as a card, or a graded slab. */
    public static boolean accepts(ItemStack s) { return !s.isEmpty() && (CardProviders.isCard(s) || Slabs.isSlab(s) || com.cardbound.card.CardIdentity.isLocation(s)); }

    /** Whether this item may go in this slot. Everything accepted may go anywhere, except where a block says otherwise (the playmat). */
    public boolean acceptsInSlot(ItemStack s, int slot) { return true; }

    /** The slot nearest to a click. */
    public int slotAt(BlockState state, BlockPos pos, Vec3 hit) {
        List<Vec3> list = positions(state);
        double lx = hit.x - pos.getX(), ly = hit.y - pos.getY(), lz = hit.z - pos.getZ(), w = heightWeight();
        int best = 0;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < list.size(); i++) {
            Vec3 p = list.get(i);
            double d = (p.x - lx) * (p.x - lx) + (p.z - lz) * (p.z - lz) + w * (p.y - ly) * (p.y - ly);
            if (d < bestD) { bestD = d; best = i; }
        }
        return best;
    }

    // ---------- the block ----------
    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return shapeFor(s); }

    @Override
    public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override
    public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    @Override
    public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CardDisplayBlockEntity(pos, state); }

    /** Comparators read how many cards are on it. */
    @Override
    public boolean hasAnalogOutputSignal(BlockState s) { return true; }

    @Override
    public int getAnalogOutputSignal(BlockState s, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof CardDisplayBlockEntity be ? be.count() : 0;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CardDisplayBlockEntity be)) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        int slot = slotAt(state, pos, hit.getLocation());
        boolean putting = accepts(held) && acceptsInSlot(held, slot);
        if (!putting && !(held.isEmpty() && !be.get(slot).isEmpty())) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        if (!be.get(slot).isEmpty()) {                          // take it back (and swap when a card is held)
            ItemStack out = be.take(slot);
            if (!player.getInventory().add(out)) player.drop(out, false);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8f, 1.0f);
        }
        if (putting && be.put(slot, held)) {
            if (!player.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8f, 1.0f);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CardDisplayBlockEntity be) be.dropContents(level, pos);
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Rotates a box written for a NORTH-facing block (back towards -Z) to {@code facing}. Coordinates are in pixels. */
    protected static VoxelShape rotated(Direction facing, double x1, double y1, double z1, double x2, double y2, double z2) {
        return switch (facing) {
            case EAST -> Shapes.box((16 - z2) / 16, y1 / 16, x1 / 16, (16 - z1) / 16, y2 / 16, x2 / 16);
            case SOUTH -> Shapes.box((16 - x2) / 16, y1 / 16, (16 - z2) / 16, (16 - x1) / 16, y2 / 16, (16 - z1) / 16);
            case WEST -> Shapes.box(z1 / 16, y1 / 16, (16 - x2) / 16, z2 / 16, y2 / 16, (16 - x1) / 16);
            default -> Shapes.box(x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16);
        };
    }
}
