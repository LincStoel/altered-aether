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
package com.linc.alteredaether.compat.sail;

import com.linc.alteredaether.compat.AetherSail;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * An Aether sail: a thin panel of cold aercloud film in a skyroot frame, its cloudy front facing {@link #FACING} and
 * its mirrored back the other way. In the Aether it rides the currents of essence: on a Sable ship, every sail of a
 * sheet of at least {@link SailSheet#minSheet()} pushes the ship the way its front faces (see
 * {@link AetherSailBlockEntity}). A redstone signal to any sail of a sheet stills the whole sheet.
 *
 * <p>{@link #LIT} is whether the sail is catching the currents: in the Aether, in a big enough sheet and unpowered.
 * Unlit, its film fades almost clear and only the frame shows.
 */
public class AetherSailBlock extends DirectionalBlock implements EntityBlock, IWrenchable {
    public static final MapCodec<AetherSailBlock> CODEC = simpleCodec(AetherSailBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape[] SHAPES = {
            Block.box(0, 7, 0, 16, 9, 16), Block.box(0, 7, 0, 16, 9, 16),
            Block.box(0, 0, 7, 16, 16, 9), Block.box(0, 0, 7, 16, 16, 9),
            Block.box(7, 0, 0, 9, 16, 16), Block.box(7, 0, 0, 9, 16, 16)};

    public AetherSailBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    /**
     * Placed against another sail, it joins that sail's sheet, facing the same way; otherwise its front faces the way
     * the player looks, which is the way it will push.
     */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState against = context.getLevel().getBlockState(
                context.getClickedPos().relative(context.getClickedFace().getOpposite()));
        Direction facing = against.is(this) ? against.getValue(FACING) : context.getNearestLookingDirection();
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).ordinal()];
    }

    /** The frame's edge isn't drawn where the sheet goes on, so a sheet reads as one film, framed only round it. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return side.getAxis() != state.getValue(FACING).getAxis() && SailSheet.joins(adjacent, state.getValue(FACING))
                || super.skipRendering(state, adjacent, side);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!old.is(this) || old.getValue(FACING) != state.getValue(FACING)) {
            rescanAround(level, pos, state);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        boolean stillSail = now.is(this) && now.getValue(FACING) == state.getValue(FACING);
        super.onRemove(state, level, pos, now, moved);
        if (!stillSail) {
            // a sheet broken in two: each piece counts itself again
            rescanAround(level, pos, state);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from,
                                   boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        rescan(level, pos);
    }

    /** Has the sail at {@code pos} and its neighbours in the sheet's plane count their sheets again soon. */
    private static void rescanAround(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide) {
            return;
        }
        rescan(level, pos);
        for (Direction side : SailSheet.inPlane(state.getValue(FACING))) {
            rescan(level, pos.relative(side));
        }
    }

    private static void rescan(Level level, BlockPos pos) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AetherSailBlockEntity sail) {
            sail.requestScan();
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AetherSailBlockEntity(pos, state);
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                          BlockEntityType<T> type) {
        if (type != AetherSail.SAIL_BLOCK_ENTITY.get()) {
            return null;
        }
        return level.isClientSide
                ? (l, pos, s, be) -> ((AetherSailBlockEntity) be).clientTick()
                : (l, pos, s, be) -> ((AetherSailBlockEntity) be).serverTick();
    }
}
