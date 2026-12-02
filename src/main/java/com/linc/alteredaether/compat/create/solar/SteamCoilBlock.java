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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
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
 * The steam coil: set under a Create boiler, it burns steam into heat as a blaze burner burns fuel (see
 * {@link SteamCoilBlockEntity}) and gives the boiler heat {@link #HEAT}. The heat is in the block state because a
 * boiler looks again at the blocks under it only when one of them changes.
 */
public class SteamCoilBlock extends Block implements EntityBlock {
    /** The heat it gives the boiler over it: 0 (none), 1 (as a lit blaze burner) or 2 (as a superheated one). */
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 2);

    public SteamCoilBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HEAT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HEAT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamCoilBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                            BlockEntityType<T> type) {
        if (level.isClientSide || type != CreateSolar.STEAM_COIL_BLOCK_ENTITY.get()) {
            return null;
        }
        return (tickLevel, pos, tickState, entity) -> ((SteamCoilBlockEntity) entity).serverTick();
    }

    /** Wisps of steam curl out of the coil's sides while it runs. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int heat = state.getValue(HEAT);
        if (heat == 0 || random.nextInt(3 - heat) != 0) {
            return;
        }
        Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        double x = pos.getX() + 0.5 + side.getStepX() * 0.52 + (random.nextDouble() - 0.5) * 0.6 * Math.abs(side.getStepZ());
        double z = pos.getZ() + 0.5 + side.getStepZ() * 0.52 + (random.nextDouble() - 0.5) * 0.6 * Math.abs(side.getStepX());
        double y = pos.getY() + 0.3 + random.nextDouble() * 0.5;
        level.addParticle(ParticleTypes.WHITE_SMOKE, x, y, z, side.getStepX() * 0.02, 0.03, side.getStepZ() * 0.02);
    }
}
