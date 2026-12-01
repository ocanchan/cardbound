package com.cardbound.display;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * One player's half of a duel playmat: a flat 1x1 mat lying on a table. Two of them placed facing each other make the whole mat.
 * <pre>
 *            far edge (the opponent's side)
 *     +---------[ location, half ]---------+
 *     |                                    |
 *     |  [deck]                            |
 *     |                                    |
 *     |        [play]       [play]         |
 *     +------------------------------------+
 *            near edge (the player)
 * </pre>
 * Slots: 0 = left play slot (spade), 1 = right play slot (spade), 2 = deck (heart), 3 = location (diamond).
 * FACING is the direction the player looked when placing it, so the far edge is that way. The cards lie flat, face up, with their top
 * pointing at the far edge. The location card lies sideways across the far edge, half on this mat and half on the opposite one.
 * Purely cosmetic, like every display block.
 */
public class PlaymatBlock extends CardDisplayBlock {
    public static final int SLOT_PLAY_LEFT = 0, SLOT_PLAY_RIGHT = 1, SLOT_DECK = 2, SLOT_LOCATION = 3;

    /** Thickness of the mat: one pixel. Cards rest on top of it. */
    private static final double TOP = 1.0 / 16.0;
    private static final double LIFT = TOP + 0.004;

    /**
     * Slot centres for a mat whose far edge is NORTH, as (u, v): u runs left to right as the player sees it, v from the near edge (0)
     * to the far edge (1). Measured off the mat artwork (textures/block/playmat_lines.png; the fancy mat's slots sit in the same places), keep them in step.
     */
    private static final double[][] UV = {
            {0.326, 0.230},   // play, left
            {0.677, 0.230},   // play, right
            {0.172, 0.646},   // deck
            {0.500, 1.000},   // location, centred on the far edge
    };

    /** Dark charcoal, with bright outlines. The colour an undyed mat has. */
    public static final int DEFAULT_COLOR = 0x1C1C1F;
    private static final int DARK_LINES = 0x1C1C1F, LIGHT_LINES = 0xE2E2E2;

    /** The standard mat is dyeable; the fancy mat (navy, gold) has a fixed look and ignores dye. */
    private final boolean dyeable;

    public PlaymatBlock(BlockBehaviour.Properties p) { this(p, true); }

    public PlaymatBlock(BlockBehaviour.Properties p, boolean dyeable) { super(p); this.dyeable = dyeable; }

    public boolean dyeable() { return dyeable; }

    /** The outline colour for a mat colour: dark lines on a bright mat, bright lines on a dark mat. */
    public static int outlineFor(int rgb) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        return 0.299 * r + 0.587 * g + 0.114 * b > 140 ? DARK_LINES : LIGHT_LINES;
    }

    /** The colour of the mat at a position (undyed = {@link #DEFAULT_COLOR}). */
    public static int colorAt(BlockGetter level, BlockPos pos) {
        if (level != null && pos != null && level.getBlockEntity(pos) instanceof CardDisplayBlockEntity be && be.color() >= 0) return be.color();
        return DEFAULT_COLOR;
    }

    /** Right-click with a dye to dye the mat in place (the cards on it stay). Otherwise it works like every display block. */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (dyeable && held.getItem() instanceof DyeItem dye && level.getBlockEntity(pos) instanceof CardDisplayBlockEntity be) {
            int rgb = dye.getDyeColor().getTextColor();
            if (colorAt(level, pos) == rgb) return InteractionResult.PASS;
            if (level.isClientSide) return InteractionResult.SUCCESS;
            be.setColor(rgb);
            if (!player.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.8f, 1.0f);
            return InteractionResult.CONSUME;
        }
        return super.use(state, level, pos, player, hand, hit);
    }

    /** Pick block keeps the colour. */
    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        ItemStack stack = super.getCloneItemStack(level, pos, state);
        if (dyeable && level.getBlockEntity(pos) instanceof CardDisplayBlockEntity be && be.color() >= 0 && stack.getItem() instanceof PlaymatItem item) item.setColor(stack, be.color());
        return stack;
    }

    @Override
    public List<Vec3> positions(BlockState s) {
        Direction f = s.getValue(FACING);
        List<Vec3> out = new ArrayList<>(UV.length);
        for (double[] uv : UV) {
            double x = uv[0], z = 1.0 - uv[1];                  // facing NORTH: right = +X, far = -Z
            double rx, rz;
            switch (f) {
                case EAST -> { rx = 1.0 - z; rz = x; }
                case SOUTH -> { rx = 1.0 - x; rz = 1.0 - z; }
                case WEST -> { rx = z; rz = 1.0 - x; }
                default -> { rx = x; rz = z; }
            }
            out.add(new Vec3(rx, LIFT, rz));
        }
        return out;
    }

    /** The location slot takes location cards only, and the other slots take everything but. */
    @Override
    public boolean acceptsInSlot(ItemStack s, int slot) {
        boolean location = com.cardbound.card.CardIdentity.isLocation(s);
        return (slot == SLOT_LOCATION) == location;
    }

    /** The side the player stands on, so the card's top points away from them. */
    @Override public Direction front(BlockState s) { return s.getValue(FACING).getOpposite(); }

    @Override public boolean cardFlat() { return true; }

    /** The location card lies sideways. */
    @Override public float cardSpin(BlockState s, int slot) { return slot == SLOT_LOCATION ? 90f : 0f; }

    /** A card on the mat is about a quarter of its width. */
    @Override public float cardScale() { return 0.42f; }

    @Override
    protected VoxelShape shapeFor(BlockState s) { return Shapes.box(0, 0, 0, 1, TOP, 1); }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection()); }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.DOWN && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, dir, neighbor, level, pos, neighborPos);
    }
}
