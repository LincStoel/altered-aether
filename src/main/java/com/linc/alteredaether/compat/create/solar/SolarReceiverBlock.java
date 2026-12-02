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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A block of a solar receiver: a solar casing, or a receiver controller. A receiver is a square column one to three
 * blocks across, controllers across its whole bottom layer and casings stacked on them (see
 * {@link SolarReceiverMultiblock}); every outer face of it takes water in and gives steam out. Placing or breaking any
 * of its blocks works the receivers about it out afresh, a tick later.
 */
public class SolarReceiverBlock extends Block implements EntityBlock, IWrenchable {
    /** How brightly the receiver glows, stepping up with the heat focused on it (see {@link #glowFor}). */
    public static final IntegerProperty GLOW = IntegerProperty.create("glow", 0, 3);
    private final boolean controller;

    public SolarReceiverBlock(boolean controller, Properties properties) {
        super(properties);
        this.controller = controller;
        registerDefaultState(defaultBlockState().setValue(GLOW, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GLOW);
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

    /** Whether this is a receiver controller (the bottom layer) rather than a casing. */
    public boolean controller() {
        return controller;
    }

    public static boolean isReceiver(BlockState state) {
        return state.getBlock() instanceof SolarReceiverBlock;
    }

    /** Like glass, the faces between two receiver blocks aren't drawn, so a column reads as one tinted body. */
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
        if (level.isClientSide || type != CreateSolar.SOLAR_RECEIVER_BLOCK_ENTITY.get()) {
            return null;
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
