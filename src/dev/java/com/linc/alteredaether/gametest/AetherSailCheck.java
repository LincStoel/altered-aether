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
package com.linc.alteredaether.gametest;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.AetherSail;
import com.linc.alteredaether.compat.sail.AetherSailBlock;
import com.linc.alteredaether.compat.sail.AetherSailBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * The Aether sail's checks (see {@link AetherSailTests}). The GameTest server has no Aether, so these let the sails
 * work anywhere ({@link AetherSailBlockEntity#anyDimension}).
 *
 * <ul>
 *   <li>sheet: 7 sails in a row stay dark; the 8th lights all 8; a redstone block by any one stills them all; taken
 *   away, they light again; breaking the 4th splits the row into 3 and 4, both too small.</li>
 *   <li>crossed: 8 sails in a row, alternately facing up and north, make two sheets of 4: none lights.</li>
 *   <li>ships: Sable ships built in the sky near the origin and assembled. "eight" (a sheet of 8 facing east, the
 *   world loaded far ahead) must move east; "seven" (7 sails) must not move across; "edge" (8 sails, nothing loaded
 *   ahead of it) must be held back to a crawl by the look-ahead.</li>
 * </ul>
 */
final class AetherSailCheck {
    private static final int HEIGHT = 100;

    private AetherSailCheck() {
    }

    private static BlockState sail(Direction facing) {
        return AetherSail.SAIL.get().defaultBlockState().setValue(AetherSailBlock.FACING, facing);
    }

    private static boolean lit(GameTestHelper helper, BlockPos pos) {
        BlockState state = helper.getBlockState(pos);
        return state.getBlock() instanceof AetherSailBlock && state.getValue(AetherSailBlock.LIT);
    }

    private static int litCount(GameTestHelper helper, int y, int length) {
        int lit = 0;
        for (int x = 0; x < length; x++) {
            if (lit(helper, new BlockPos(1 + x, y, 1))) {
                lit++;
            }
        }
        return lit;
    }

    static void sheet(GameTestHelper helper) {
        AetherSailBlockEntity.anyDimension = true;
        int y = 2;
        for (int x = 0; x < 7; x++) {
            helper.setBlock(new BlockPos(1 + x, y, 1), sail(Direction.UP));
        }
        List<String> failures = new ArrayList<>();
        helper.runAfterDelay(10, () -> {
            if (litCount(helper, y, 7) != 0) {
                failures.add("7 sails should stay dark, " + litCount(helper, y, 7) + " lit");
            }
            helper.setBlock(new BlockPos(8, y, 1), sail(Direction.UP));
        });
        helper.runAfterDelay(20, () -> {
            if (litCount(helper, y, 8) != 8) {
                failures.add("8 sails should all light, " + litCount(helper, y, 8) + " lit");
            }
            helper.setBlock(new BlockPos(8, y - 1, 1), Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(30, () -> {
            if (litCount(helper, y, 8) != 0) {
                failures.add("a signal to one sail should still the sheet, " + litCount(helper, y, 8) + " lit");
            }
            helper.setBlock(new BlockPos(8, y - 1, 1), Blocks.AIR);
        });
        helper.runAfterDelay(40, () -> {
            if (litCount(helper, y, 8) != 8) {
                failures.add("without the signal the sheet should light again, " + litCount(helper, y, 8) + " lit");
            }
            helper.setBlock(new BlockPos(4, y, 1), Blocks.AIR);
        });
        helper.runAfterDelay(50, () -> {
            if (litCount(helper, y, 8) != 0) {
                failures.add("a sheet split into 3 and 4 should go dark, " + litCount(helper, y, 8) + " lit");
            }
            if (failures.isEmpty()) {
                helper.succeed();
            } else {
                helper.fail(String.join("; ", failures));
            }
        });
    }

    static void crossed(GameTestHelper helper) {
        AetherSailBlockEntity.anyDimension = true;
        int y = 2;
        for (int x = 0; x < 8; x++) {
            helper.setBlock(new BlockPos(1 + x, y, 1), sail(x % 2 == 0 ? Direction.UP : Direction.NORTH));
        }
        helper.runAfterDelay(20, () -> {
            int lit = litCount(helper, y, 8);
            if (lit != 0) {
                helper.fail("sails facing two ways are two sheets of 4 and shouldn't light, " + lit + " lit");
            } else {
                helper.succeed();
            }
        });
    }

    /** A ship, and where it started. */
    private record Ship(String name, ServerSubLevel subLevel, double startX, double startZ) {
        double x() {
            return subLevel.logicalPose().position().x();
        }

        double z() {
            return subLevel.logicalPose().position().z();
        }

        double vx() {
            return subLevel.latestLinearVelocity.x();
        }

        String describe() {
            return String.format("%s: moved %.2f east, %.2f south, at %.2f, %.2f, %.2f blocks/s, turned %s (removed %s)",
                    name, x() - startX, z() - startZ, subLevel.latestLinearVelocity.x(),
                    subLevel.latestLinearVelocity.y(), subLevel.latestLinearVelocity.z(),
                    subLevel.logicalPose().orientation(), subLevel.isRemoved())
                    + "; " + com.linc.alteredaether.compat.sail.SailShips.describe(subLevel);
        }
    }

    static void ships(GameTestHelper helper) {
        AetherSailBlockEntity.anyDimension = true;
        ServerLevel level = helper.getLevel();
        List<Ship> ships = List.of(
                build(level, 0, 8, 14, "eight"),
                build(level, 1, 7, 14, "seven"),
                build(level, 2, 8, 0, "edge"));
        double[] edgeTop = {0};
        for (int tick = 20; tick <= 300; tick += 20) {
            int at = tick;
            helper.runAfterDelay(tick, () -> {
                for (Ship ship : ships) {
                    log("tick " + at + " " + ship.describe());
                }
                edgeTop[0] = Math.max(edgeTop[0], ships.get(2).vx());
            });
        }
        helper.runAfterDelay(305, () -> {
            List<String> failures = new ArrayList<>();
            Ship eight = ships.get(0), seven = ships.get(1), edge = ships.get(2);
            if (eight.x() - eight.startX() - (seven.x() - seven.startX()) < 1) {
                failures.add("a sheet of 8 should push its ship east: " + eight.describe() + "; " + seven.describe());
            }
            if (Math.hypot(seven.subLevel().latestLinearVelocity.x(), seven.subLevel().latestLinearVelocity.z()) > 0.05) {
                failures.add("7 sails shouldn't push: " + seven.describe());
            }
            if (edgeTop[0] > 2) {
                failures.add(String.format("with nothing loaded ahead the ship should crawl, got to %.2f blocks/s",
                        edgeTop[0]));
            }
            for (int slot = 0; slot < 3; slot++) {
                release(level, slot);
            }
            if (failures.isEmpty()) {
                helper.succeed();
            } else {
                helper.fail(String.join("; ", failures));
            }
        });
    }

    private static int baseX() {
        return 512;
    }

    private static int baseZ(int slot) {
        return 48 + slot * 48;
    }

    /** Ships stand away from the spawn chunks; their own chunk and {@code ahead} chunks east of it stay loaded. */
    private static void force(ServerLevel level, int slot, int ahead, boolean on) {
        int cz = baseZ(slot) >> 4;
        for (int cx = (baseX() >> 4) - 1; cx <= (baseX() >> 4) + ahead; cx++) {
            level.setChunkForced(cx, cz, on);
        }
    }

    private static final int[] AHEAD = new int[3];

    private static void release(ServerLevel level, int slot) {
        force(level, slot, AHEAD[slot], false);
    }

    /**
     * A ship: a hull of 2 x 4 stone held up by two blocks of Aeronautics' levitite over it, and on it a sheet of {@code sails} (up to 8, 2 high and 4 across) facing east, with
     * {@code ahead} chunks of world east of it kept loaded.
     */
    private static Ship build(ServerLevel level, int slot, int sails, int ahead, String name) {
        AHEAD[slot] = ahead;
        force(level, slot, ahead, true);
        BlockPos base = new BlockPos(baseX(), HEIGHT, baseZ(slot));
        List<BlockPos> blocks = new ArrayList<>();
        BlockState levitite = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("aeronautics", "levitite"))
                .defaultBlockState();
        for (int z = 0; z < 4; z++) {
            for (int x = 0; x < 2; x++) {
                BlockPos hull = base.south(z).west(x);
                level.setBlock(hull, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                blocks.add(hull);
            }
        }
        // the lift over the hull's middle, so the ship hangs steady beneath it
        for (int z = 1; z <= 2; z++) {
            BlockPos lift = base.above(3).south(z).west();
            level.setBlock(lift, levitite, Block.UPDATE_ALL);
            blocks.add(lift);
        }
        for (int i = 0; i < sails; i++) {
            BlockPos pos = base.above(1 + i / 4).south(i % 4);
            level.setBlock(pos, sail(Direction.EAST), Block.UPDATE_ALL);
            blocks.add(pos);
        }
        ServerSubLevel subLevel = SubLevelAssemblyHelper.assembleBlocks(level, base, blocks,
                new BoundingBox3i(base.west(), base.above(3).south(3)));
        double x = subLevel.logicalPose().position().x(), z = subLevel.logicalPose().position().z();
        log(name + ": assembled at " + String.format("%.2f, %.2f, mass %.2f", x, z,
                subLevel.getMassTracker().getMass()));
        return new Ship(name, subLevel, x, z);
    }

    private static void log(String message) {
        AlteredAether.LOGGER.info("Aether sail check: {}", message);
    }
}
