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
package com.linc.alteredaether.worldgen.feature;

import com.linc.alteredaether.worldgen.basin.BasinField;
import com.linc.alteredaether.worldgen.basin.BasinSite;
import com.linc.alteredaether.worldgen.basin.BasinType;
import com.linc.alteredaether.worldgen.basin.RiverField;
import com.linc.alteredaether.worldgen.basin.RiverSite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.List;

/**
 * Plugs whatever has been cut under a basin's water since {@link BasinFillFeature} filled it. The Aether's dungeons are
 * placed at the very last step of decoration, long after the fill, and their rooms can open under a lake's bed or
 * through its bank. This runs at that same step, after the structures, and fills every open block under or beside the
 * basin's water with the basin's own stone, so nothing drains away when the water first ticks. Only this chunk's
 * columns are written.
 */
public final class BasinSealFeature extends Feature<NoneFeatureConfiguration> {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    public BasinSealFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BasinField field = BasinField.get(level.getLevel().dimension());
        if (field == null) {
            return false;
        }
        ChunkPos chunk = new ChunkPos(context.origin());
        boolean placed = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (BasinSite site : field.sitesTouching(chunk.getMinBlockX(), chunk.getMinBlockZ(), chunk.getMaxBlockX(),
                chunk.getMaxBlockZ())) {
            BlockState seal = BasinFillFeature.seal(site.type());
            int water = site.waterLevel(), bottom = water - site.maxDepth() - 4;
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                    if (site.reach(x, z) > 1.3) {
                        continue;
                    }
                    // Top down, so a block sealed here no longer counts as open beside the one under it.
                    for (int y = water; y >= bottom; y--) {
                        if (level.getBlockState(pos.set(x, y, z)).isAir() && besideWater(level, site, x, y, z)) {
                            level.setBlock(pos.set(x, y, z), seal, Block.UPDATE_CLIENTS);
                            placed = true;
                        }
                    }
                }
            }
        }
        placed |= rivers(level, chunk, pos);
        return placed;
    }

    /**
     * The rivers likewise, with holystone. Under the water only blocks with river water right over them are plugged,
     * so the open columns past an edge, where a river spills, stay open; on the banks, any opening beside the water up
     * to its level is, which also closes the odd low bank the water would have run over.
     */
    private static boolean rivers(WorldGenLevel level, ChunkPos chunk, BlockPos.MutableBlockPos pos) {
        RiverField field = RiverField.get(level.getLevel().dimension());
        if (field == null) {
            return false;
        }
        List<RiverSite> rivers = field.riversInChunk(chunk.x, chunk.z);
        if (rivers.isEmpty()) {
            return false;
        }
        BlockState seal = BasinFillFeature.seal(BasinType.POOL);
        RiverSite.Column column = new RiverSite.Column(), beside = new RiverSite.Column();
        boolean placed = false;
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                if (!riverAt(rivers, x, z, column) || !column.wet && column.edge > 3) {
                    continue;
                }
                for (int y = column.level; y >= column.bed - 4; y--) {
                    if (!level.getBlockState(pos.set(x, y, z)).isAir()) {
                        continue;
                    }
                    boolean open;
                    if (column.wet) {
                        open = y < column.level && !level.getFluidState(pos.set(x, y + 1, z)).isEmpty();
                    } else {
                        open = false;
                        for (Direction side : SIDES) {
                            int nx = x + side.getStepX(), nz = z + side.getStepZ();
                            if (riverAt(rivers, nx, nz, beside) && beside.wet && y <= beside.level
                                    && !level.getFluidState(pos.set(nx, y, nz)).isEmpty()) {
                                open = true;
                                break;
                            }
                        }
                    }
                    if (open) {
                        level.setBlock(pos.set(x, y, z), seal, Block.UPDATE_CLIENTS);
                        FeatureStats.placed("river_seal");
                        placed = true;
                    }
                }
            }
        }
        return placed;
    }

    private static boolean riverAt(List<RiverSite> rivers, int x, int z, RiverSite.Column out) {
        for (RiverSite river : rivers) {
            if (river.column(x, z, out)) {
                return true;
            }
        }
        return false;
    }

    /** Whether the basin's own water lies over this block or beside it. */
    private static boolean besideWater(WorldGenLevel level, BasinSite site, int x, int y, int z) {
        if (site.inFootprint(x, z) && !level.getFluidState(new BlockPos(x, y + 1, z)).isEmpty()) {
            return true;
        }
        for (Direction side : SIDES) {
            int nx = x + side.getStepX(), nz = z + side.getStepZ();
            if (site.inFootprint(nx, nz) && !level.getFluidState(new BlockPos(nx, y, nz)).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
