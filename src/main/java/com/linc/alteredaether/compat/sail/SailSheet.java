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

import com.linc.alteredaether.config.AAServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A sheet: Aether sails joined edge to edge in one plane, all facing the same way, as a windmill's sails join. A sheet
 * catches the currents only with at least {@link #minSheet()} sails, and none of it while any of its sails has a
 * redstone signal.
 */
public record SailSheet(List<BlockPos> sails, boolean powered) {
    /** The most sails one count follows; a bigger sheet is simply counted as this big. */
    public static final int MAX_SHEET = 1024;

    private static final Direction[][] PLANES = new Direction[3][];

    static {
        for (Direction.Axis axis : Direction.Axis.values()) {
            List<Direction> sides = new ArrayList<>();
            for (Direction side : Direction.values()) {
                if (side.getAxis() != axis) {
                    sides.add(side);
                }
            }
            PLANES[axis.ordinal()] = sides.toArray(Direction[]::new);
        }
    }

    /** The four sides a sail facing {@code facing} joins its sheet on. */
    public static Direction[] inPlane(Direction facing) {
        return PLANES[facing.getAxis().ordinal()];
    }

    /** Whether {@code state} is a sail of the same sheet as one facing {@code facing}. */
    public static boolean joins(BlockState state, Direction facing) {
        return state.getBlock() instanceof AetherSailBlock && state.getValue(AetherSailBlock.FACING) == facing;
    }

    /** Counts the sheet the sail at {@code start} (facing {@code facing}) belongs to. Loaded blocks only. */
    public static SailSheet scan(Level level, BlockPos start, Direction facing) {
        List<BlockPos> sails = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(start);
        seen.add(start);
        boolean powered = false;
        Direction[] sides = inPlane(facing);
        while (!open.isEmpty() && sails.size() < MAX_SHEET) {
            BlockPos pos = open.poll();
            sails.add(pos);
            powered |= level.hasNeighborSignal(pos);
            for (Direction side : sides) {
                BlockPos next = pos.relative(side);
                if (seen.add(next) && level.isLoaded(next) && joins(level.getBlockState(next), facing)) {
                    open.add(next);
                }
            }
        }
        return new SailSheet(sails, powered);
    }

    /**
     * The fewest sails a sheet needs to catch anything (8 by default, as a Create windmill needs 8): the server
     * config's {@code min_sheet}, never more than {@link #MAX_SHEET}.
     */
    public static int minSheet() {
        return Math.min(MAX_SHEET, AAServerConfig.get(AAServerConfig.SAIL_MIN_SHEET));
    }

    public boolean big() {
        return sails.size() >= minSheet();
    }

    /**
     * The share of its push each sail gives, so the sheet's thrust climbs in whole steps of {@link #minSheet()} sails,
     * as a Create windmill's speed does: a sheet of 8 to 15 pushes as 8 sails, 16 to 23 as 16. Zero below one step.
     */
    public double share() {
        return SailMath.stepShare(sails.size(), minSheet());
    }

    /** The sheet's first sail by position, which alone sounds for the sheet. */
    public BlockPos leader() {
        BlockPos best = sails.getFirst();
        for (BlockPos pos : sails) {
            if (pos.asLong() < best.asLong()) {
                best = pos;
            }
        }
        return best;
    }
}
