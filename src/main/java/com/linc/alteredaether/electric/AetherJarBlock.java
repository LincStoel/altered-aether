/*
 * Altered Aether
 * Copyright (C) 2026 Linc Stoel
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later
 * version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not, see
 * <https://www.gnu.org/licenses/>.
 */
package com.linc.alteredaether.electric;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Aether Jar, a Leyden jar of aerogel stoppered with skyroot, a lightning rod's copper running down its middle.
 * Lightning on it, or on a rod stood on its top, charges it (see {@link ElectricStrikes}); its charge is in
 * {@link AetherJarBlockEntity}. {@link #CHARGE} is how full it is, for the glow and the comparator. It is placed in any
 * rotation, like a lightning rod: {@link #FACING} is the way its stopper points. Power goes in at its bottom and out at
 * its top, whichever way that is.
 *
 * <p>Jars of one kind facing one way merge into large jars by Create's fluid tank rules ({@link JarMultiblock}).
 * {@link #TOP}, {@link #BOTTOM} and {@link #WALLS} say where a block sits in its jar, in the upright model's own frame;
 * {@link #ROD} is set down a column whose top has a lightning rod on it, where the copper runs down inside. Every large
 * jar has a neck and stopper: a jar one block wide on its top block, a wider one centred over its top and as wide as
 * the jar is (drawn by AetherJarRenderer, since no one block knows the jar's width). A jar on its own (top, bottom
 * and every wall at once) is drawn as it always was.
 *
 * <p>The creative jar ({@link #creative}) is never empty and gives out as much as is asked of it, like Create's
 * creative motor.
 */
public class AetherJarBlock extends BaseEntityBlock {
    public static final MapCodec<AetherJarBlock> CODEC = simpleCodec(AetherJarBlock::new);
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 4);
    public static final DirectionProperty FACING = DirectionalBlock.FACING;
    /** The block is the top layer of its jar. */
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    /** The block is the bottom layer of its jar. */
    public static final BooleanProperty BOTTOM = BooleanProperty.create("bottom");
    /** The jar's outer wall is on the block's side, the model's own north, east, south and west in turn. */
    public static final BooleanProperty[] WALLS = {BooleanProperty.create("wall_north"),
            BooleanProperty.create("wall_east"), BooleanProperty.create("wall_south"), BooleanProperty.create("wall_west")};
    /** A lightning rod stands on top of this block's column of a large jar. */
    public static final BooleanProperty ROD = BooleanProperty.create("rod");
    /** How far in from the block's edge a large jar's walls are, in pixels. */
    public static final double INSET = 2;
    /** Where a large jar's lid is in its top layer, in pixels, leaving room for a neck and stopper under a rod. */
    public static final double LID = 12;
    private static final Map<Integer, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    private final boolean creative;

    public AetherJarBlock(Properties properties) {
        this(properties, false);
    }

    public AetherJarBlock(Properties properties, boolean creative) {
        super(properties);
        this.creative = creative;
        BlockState state = stateDefinition.any().setValue(CHARGE, creative ? 4 : 0).setValue(FACING, Direction.UP)
                .setValue(TOP, true).setValue(BOTTOM, true).setValue(ROD, false);
        for (BooleanProperty wall : WALLS) {
            state = state.setValue(wall, true);
        }
        registerDefaultState(state);
    }

    /** Whether the block is a jar on its own, not part of a large one. */
    public static boolean single(BlockState state) {
        if (!state.getValue(TOP) || !state.getValue(BOTTOM)) {
            return false;
        }
        for (BooleanProperty wall : WALLS) {
            if (!state.getValue(wall)) {
                return false;
            }
        }
        return true;
    }

    /** Whether this is the creative jar, endless and never charged. */
    public boolean creative() {
        return creative;
    }

    /**
     * The jar, either kind, a lightning rod at {@code rod} stands on: the jar's top against the rod's foot, whichever
     * way the two are turned (so the rod points the way the jar does); null if none.
     */
    @Nullable
    public static BlockPos jarUnder(BlockGetter level, BlockPos rod) {
        BlockState state = level.getBlockState(rod);
        if (!state.is(Blocks.LIGHTNING_ROD)) {
            return null;
        }
        BlockPos at = rod.relative(state.getValue(LightningRodBlock.FACING).getOpposite());
        return rodOn(level.getBlockState(at), state) ? at : null;
    }

    /** Whether {@code rod}, set against the top of {@code jar}, stands on it foot first. */
    public static boolean rodOn(BlockState jar, BlockState rod) {
        return jar.getBlock() instanceof AetherJarBlock && rod.is(Blocks.LIGHTNING_ROD)
                && rod.getValue(LightningRodBlock.FACING) == jar.getValue(FACING);
    }

    /** An upright box (pixels) turned as the model is so its top points {@code facing}. */
    private static VoxelShape box(Direction facing, double x0, double y0, double z0, double x1, double y1, double z1) {
        double[] a = JarMultiblock.turn(facing, x0, y0, z0), b = JarMultiblock.turn(facing, x1, y1, z1);
        return box(Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.min(a[2], b[2]),
                Math.max(a[0], b[0]), Math.max(a[1], b[1]), Math.max(a[2], b[2]));
    }

    private static VoxelShape shapeOf(BlockState state) {
        Direction facing = state.getValue(FACING);
        if (single(state)) {
            return Shapes.or(box(facing, 3, 0, 3, 13, 12, 13), box(facing, 5, 12, 5, 11, 16, 11));
        }
        // the model's north is -z, east +x, south +z, west -x
        double x0 = state.getValue(WALLS[3]) ? INSET : 0, x1 = state.getValue(WALLS[1]) ? 16 - INSET : 16;
        double z0 = state.getValue(WALLS[0]) ? INSET : 0, z1 = state.getValue(WALLS[2]) ? 16 - INSET : 16;
        boolean top = state.getValue(TOP);
        VoxelShape shape = box(facing, x0, 0, z0, x1, top ? LID : 16, z1);
        if (top && x0 > 0 && x1 < 16 && z0 > 0 && z1 < 16) {
            // a jar one block wide: its neck and stopper
            shape = Shapes.or(shape, box(facing, 5, LID, 5, 11, 15, 11));
        }
        if (top && state.getValue(ROD)) {
            shape = Shapes.or(shape, box(facing, 7, LID, 7, 9, 16, 9));
        }
        return shape;
    }

    /** The shape's key: everything but the charge. */
    private static int shapeKey(BlockState state) {
        int key = state.getValue(FACING).ordinal();
        key = key * 2 + (state.getValue(TOP) ? 1 : 0);
        key = key * 2 + (state.getValue(BOTTOM) ? 1 : 0);
        key = key * 2 + (state.getValue(ROD) ? 1 : 0);
        for (BooleanProperty wall : WALLS) {
            key = key * 2 + (state.getValue(wall) ? 1 : 0);
        }
        return key;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGE, FACING, TOP, BOTTOM, ROD);
        builder.add(WALLS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getClickedFace());
        return state.setValue(ROD, rodOn(state, context.getLevel().getBlockState(
                context.getClickedPos().relative(context.getClickedFace()))));
    }

    /**
     * A rod set on or taken off a large jar's top shows or hides the neck there and the copper down its column: the
     * top block sees the rod, and each block under it copies the one above.
     */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level,
                                     BlockPos pos, BlockPos neighbourPos) {
        if (direction != state.getValue(FACING)) {
            return state;
        }
        boolean rod = state.getValue(TOP) ? rodOn(state, neighbour)
                : neighbour.getBlock() instanceof AetherJarBlock && neighbour.getValue(ROD);
        return state.setValue(ROD, rod);
    }

    /**
     * A jar set down joins the jars around it; one turned leaves its old jar for a new one. That is done a tick later:
     * while the block is being placed its block entity isn't set up yet, and would be left with the state from before.
     */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!level.isClientSide && (!old.is(state.getBlock()) || old.getValue(FACING) != state.getValue(FACING))) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        JarMultiblock.reform(level, List.of(pos), null);
    }

    /** A jar broken out of a large one takes its share of the charge; the rest re-forms without it. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replaced, boolean moving) {
        if (level instanceof ServerLevel server && !replaced.is(state.getBlock())
                && level.getBlockEntity(pos) instanceof AetherJarBlockEntity jar) {
            List<BlockPos> around = new ArrayList<>();
            for (Direction direction : Direction.values()) {
                around.add(pos.relative(direction));
            }
            JarMultiblock.reform(server, around, jar);
        }
        super.onRemove(state, level, pos, replaced, moving);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.computeIfAbsent(shapeKey(state), key -> shapeOf(state));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AetherJarBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, ElectricRegistries.AETHER_JAR_BLOCK_ENTITY.get(), AetherJarBlockEntity::serverTick);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof AetherJarBlockEntity jar ? jar.comparatorSignal() : 0;
    }

    /** A charged jar crackles now and then, more the fuller it is. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int charge = state.getValue(CHARGE);
        if (charge > 0 && random.nextInt(12) < charge) {
            // the jar is about a block's middle whichever way it lies
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.25 + random.nextDouble() * 0.5,
                    pos.getY() + 0.25 + random.nextDouble() * 0.5, pos.getZ() + 0.25 + random.nextDouble() * 0.5,
                    0, 0.02, 0);
        }
    }
}
