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
package com.linc.alteredaether.compat.create.solar;

import com.linc.alteredaether.compat.CreateSolar;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A solar receiver block. Receiver blocks merge as Create's fluid tanks do, into receivers up to
 * {@link SolarReceiverMultiblock#MAX_WIDTH} blocks square and any height (see {@link SolarReceiverMultiblock}). Like a
 * tank, each block draws its own part of the whole from its state: a plate where it is the receiver's top or bottom,
 * and heat-exchanger tubes on the faces that are the receiver's outside ({@link #NORTH} and the rest), so a wall of
 * them reads as one row of tubes. Pipes join on the top face of its top layer and the bottom face of its bottom layer, each
 * taking water in and giving steam out. Placing or breaking a receiver block works the receivers about it out afresh,
 * a tick later.
 */
public class SolarReceiverBlock extends Block implements EntityBlock, IWrenchable {
    /** How brightly the receiver glows, stepping up with the heat focused on it (see {@link #glowFor}). */
    public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 3);
    /** Whether this block is in its receiver's bottom (top) layer, and so carries its bottom (top) plate. */
    public static final BooleanProperty BOTTOM = BlockStateProperties.BOTTOM;
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    /** Whether this block's face that way is on the receiver's outside, and so carries tubes. */
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;

    public SolarReceiverBlock(Properties properties) {
        super(properties);
        // on its own, a block is a whole receiver: plates both ends, tubes all round
        registerDefaultState(defaultBlockState().setValue(GLOW, 0).setValue(BOTTOM, true).setValue(TOP, true)
                .setValue(NORTH, true).setValue(SOUTH, true).setValue(EAST, true).setValue(WEST, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GLOW, BOTTOM, TOP, NORTH, SOUTH, EAST, WEST);
    }

    /**
     * {@code state} shaped for the block at ({@code x}, {@code y}, {@code z}) east, up and south of the master of a
     * receiver {@code width} square and {@code layers} high.
     */
    public static BlockState shaped(BlockState state, int x, int y, int z, int width, int layers) {
        return state.setValue(BOTTOM, y == 0).setValue(TOP, y == layers - 1)
                .setValue(NORTH, z == 0).setValue(SOUTH, z == width - 1)
                .setValue(WEST, x == 0).setValue(EAST, x == width - 1);
    }

    /** The glow step for a receiver focusing {@code heat}: none, under a boiler's third, under a full boiler, more. */
    public static int glowFor(float heat) {
        if (heat <= 0) {
            return 0;
        }
        return heat < 6 ? 1 : heat < 18 ? 2 : 3;
    }

    /** Light given off at each glow step. */
    public static int light(BlockState state) {
        return switch (state.getValue(GLOW)) {
            case 1 -> 7;
            case 2 -> 11;
            case 3 -> 15;
            default -> 0;
        };
    }

    public static boolean isReceiver(BlockState state) {
        return state.getBlock() instanceof SolarReceiverBlock;
    }

    /** A face on a side that another receiver block covers isn't drawn (its model marks those faces to be culled). */
    @Override
    protected boolean skipRendering(BlockState state, BlockState neighbour, Direction side) {
        return isReceiver(neighbour) || super.skipRendering(state, neighbour, side);
    }

    @Override
    protected float getShadeBrightness(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SolarReceiverBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                            BlockEntityType<T> type) {
        if (type != CreateSolar.SOLAR_RECEIVER_BLOCK_ENTITY.get()) {
            return null;
        }
        if (level.isClientSide) {
            return (tickLevel, pos, tickState, entity) -> ((SolarReceiverBlockEntity) entity).clientTick();
        }
        return (tickLevel, pos, tickState, entity) -> ((SolarReceiverBlockEntity) entity).serverTick();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!level.isClientSide && !old.is(state.getBlock())) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!level.isClientSide && !now.is(state.getBlock())) {
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                BlockState neighbour = level.getBlockState(next);
                if (isReceiver(neighbour)) {
                    level.scheduleTick(next, neighbour.getBlock(), 1);
                }
            }
        }
        super.onRemove(state, level, pos, now, moved);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        SolarReceiverMultiblock.reform(level, pos);
    }
}
