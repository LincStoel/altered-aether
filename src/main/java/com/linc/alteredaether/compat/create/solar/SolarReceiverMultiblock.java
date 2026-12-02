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

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * How solar receiver blocks join into receivers. A receiver is a square column {@link #MAX_WIDTH} or fewer blocks
 * across: a full layer of controllers at the bottom, then every full layer of casings straight above it. Whenever a
 * receiver block comes or goes, the blocks joined to it are tiled afresh: the lowest, then north-west-most free
 * controller is a corner, and takes the widest full square of free controllers it can, then the casings over it. Blocks
 * left over (casings on nothing, a lone ragged edge) are in no receiver.
 *
 * <p>The old receivers' water and steam are pooled and shared out over the new ones by size, so rebuilding or growing a
 * receiver keeps what it held; a broken master's own fluid is lost with it.
 */
public final class SolarReceiverMultiblock {
    public static final int MAX_WIDTH = 3;
    /** Most receiver blocks looked at in one go; far more than any one receiver. */
    private static final int MAX_CELLS = 4096;

    private SolarReceiverMultiblock() {
    }

    public static void reform(ServerLevel level, BlockPos seed) {
        Map<BlockPos, SolarReceiverBlockEntity> cells = new LinkedHashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(seed);
        while (!queue.isEmpty() && cells.size() < MAX_CELLS) {
            BlockPos at = queue.poll();
            if (cells.containsKey(at) || !level.isLoaded(at)
                    || !(level.getBlockEntity(at) instanceof SolarReceiverBlockEntity entity)) {
                continue;
            }
            cells.put(at.immutable(), entity);
            for (Direction direction : Direction.values()) {
                BlockPos next = at.relative(direction);
                if (!cells.containsKey(next) && SolarReceiverBlock.isReceiver(level.getBlockState(next))) {
                    queue.add(next);
                }
            }
        }
        if (cells.isEmpty()) {
            return;
        }

        // pool the old receivers' fluid
        int water = 0;
        int steam = 0;
        FluidStack steamKind = FluidStack.EMPTY;
        Set<BlockPos> counted = new HashSet<>();
        for (SolarReceiverBlockEntity entity : cells.values()) {
            BlockPos master = entity.masterPos();
            if (master != null && counted.add(master) && cells.get(master) instanceof SolarReceiverBlockEntity old
                    && old.isMaster()) {
                water += old.waterTank().getFluidAmount();
                if (!old.steamTank().isEmpty()) {
                    steamKind = old.steamTank().getFluid();
                    steam += old.steamTank().getFluidAmount();
                }
            }
        }

        // tile the controllers afresh, lowest and north-west-most first, widest first
        LongOpenHashSet free = new LongOpenHashSet();
        cells.keySet().forEach(p -> free.add(p.asLong()));
        List<BlockPos> controllers = new ArrayList<>();
        for (BlockPos at : cells.keySet()) {
            if (controller(level.getBlockState(at))) {
                controllers.add(at);
            }
        }
        controllers.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX)
                .thenComparingInt(BlockPos::getZ));
        List<SolarReceiverBlockEntity> masters = new ArrayList<>();
        Set<BlockPos> joined = new HashSet<>();
        for (BlockPos corner : controllers) {
            if (!free.contains(corner.asLong())) {
                continue;
            }
            int width = 1;
            for (int w = MAX_WIDTH; w > 1; w--) {
                if (layerFree(level, free, corner, w, true)) {
                    width = w;
                    break;
                }
            }
            int layers = 1;
            while (corner.getY() + layers < level.getMaxBuildHeight()
                    && layerFree(level, free, corner.above(layers), width, false)) {
                layers++;
            }
            SolarReceiverBlockEntity master = cells.get(corner);
            for (int y = 0; y < layers; y++) {
                for (int x = 0; x < width; x++) {
                    for (int z = 0; z < width; z++) {
                        BlockPos at = corner.offset(x, y, z);
                        free.remove(at.asLong());
                        joined.add(at);
                        cells.get(at).join(corner, width, layers);
                    }
                }
            }
            masters.add(master);
        }
        for (Map.Entry<BlockPos, SolarReceiverBlockEntity> entry : cells.entrySet()) {
            if (!joined.contains(entry.getKey())) {
                entry.getValue().join(null, 0, 0);
            }
        }

        // share the pooled fluid out by size
        int blocks = masters.stream().mapToInt(SolarReceiverBlockEntity::blocks).sum();
        for (SolarReceiverBlockEntity master : masters) {
            int waterShare = blocks == 0 ? 0 : (int) ((long) water * master.blocks() / blocks);
            int steamShare = blocks == 0 ? 0 : (int) ((long) steam * master.blocks() / blocks);
            master.waterTank().setFluid(FluidStack.EMPTY);
            master.steamTank().setFluid(FluidStack.EMPTY);
            if (waterShare > 0) {
                master.waterTank().fill(new FluidStack(Fluids.WATER, waterShare), IFluidHandler.FluidAction.EXECUTE);
            }
            if (steamShare > 0) {
                master.steamTank().fill(steamKind.copyWithAmount(steamShare), IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    private static boolean controller(BlockState state) {
        return state.getBlock() instanceof SolarReceiverBlock block && block.controller();
    }

    /** Whether the {@code width} square from {@code corner} east and south is all free controllers (or casings). */
    private static boolean layerFree(ServerLevel level, LongOpenHashSet free, BlockPos corner, int width,
                                     boolean controllers) {
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos at = corner.offset(x, 0, z);
                if (!free.contains(at.asLong())) {
                    return false;
                }
                BlockState state = level.getBlockState(at);
                if (!SolarReceiverBlock.isReceiver(state) || controller(state) != controllers) {
                    return false;
                }
            }
        }
        return true;
    }
}
