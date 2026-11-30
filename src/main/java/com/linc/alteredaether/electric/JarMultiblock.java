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

import com.linc.alteredaether.config.AACommonConfig;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Aether Jars merging into large jars, by Create's fluid tank rules: jars of one kind facing one way that fill a square
 * across that way (up to {@code jar_max_width} on a side) and stack along it (up to {@code jar_max_length}) are one jar.
 * Its charge is held by the controller, the corner nearest the bottom, and the others pass everything to it.
 *
 * <p>Whenever a jar is placed or broken, the jars joined to it are worked out afresh ({@link #reform}): each old jar's
 * charge is shared evenly over its blocks, the blocks are tiled again from the bottom corner, biggest jar first, and
 * each new jar gets the charge of the blocks it took. A broken block keeps its share, so its item carries it away.
 *
 * <p>The block states say where each block sits in its jar, in the jar model's own frame (it is drawn upright and
 * turned by the blockstate's x then y): {@link AetherJarBlock#TOP}, {@link AetherJarBlock#BOTTOM} and a wall flag for
 * each of the model's four sides.
 */
public final class JarMultiblock {
    /** Most jar blocks looked at in one go; far more than any one jar, so only a field of jars ever reaches it. */
    private static final int MAX_CELLS = 4096;
    private static final Direction[] LOCAL_SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private JarMultiblock() {
    }

    /** The blockstate x and y turns that stand the upright jar model facing {@code facing} (as vanilla's end rod). */
    public static int[] rotation(Direction facing) {
        return switch (facing) {
            case UP -> new int[]{0, 0};
            case DOWN -> new int[]{180, 0};
            case NORTH -> new int[]{90, 0};
            case EAST -> new int[]{90, 90};
            case SOUTH -> new int[]{90, 180};
            case WEST -> new int[]{90, 270};
        };
    }

    /** A point in the upright model's frame, in pixels, turned as the model is for {@code facing}. */
    public static double[] turn(Direction facing, double x, double y, double z) {
        int[] r = rotation(facing);
        x -= 8;
        y -= 8;
        z -= 8;
        for (int i = 0; i < r[0] / 90; i++) {
            // x by 90: up goes north
            double ny = z, nz = -y;
            y = ny;
            z = nz;
        }
        for (int i = 0; i < r[1] / 90; i++) {
            // y by 90, clockwise from above: north goes east
            double nx = -z, nz = x;
            x = nx;
            z = nz;
        }
        return new double[]{x + 8, y + 8, z + 8};
    }

    /** The world way the model's own {@code local} side points when the jar faces {@code facing}. */
    public static Direction toWorld(Direction facing, Direction local) {
        double[] p = turn(facing, 8 + local.getStepX(), 8 + local.getStepY(), 8 + local.getStepZ());
        return Direction.fromDelta((int) Math.round(p[0] - 8), (int) Math.round(p[1] - 8), (int) Math.round(p[2] - 8));
    }

    /** The two ways across a jar facing {@code facing}, both positive: a large jar's square spreads along them. */
    public static Direction[] across(Direction facing) {
        return switch (facing.getAxis()) {
            case X -> new Direction[]{Direction.UP, Direction.SOUTH};
            case Y -> new Direction[]{Direction.EAST, Direction.SOUTH};
            case Z -> new Direction[]{Direction.EAST, Direction.UP};
        };
    }

    /** Every block of the jar whose controller is at {@code controller}, layer by layer from the bottom. */
    public static void forEachCell(BlockPos controller, Direction facing, int width, int length, Consumer<BlockPos> action) {
        Direction[] across = across(facing);
        for (int layer = 0; layer < length; layer++) {
            for (int a = 0; a < width; a++) {
                for (int b = 0; b < width; b++) {
                    action.accept(controller.relative(facing, layer).relative(across[0], a).relative(across[1], b));
                }
            }
        }
    }

    /** Whether {@code pos} is a block of the jar whose controller is at {@code controller}. */
    public static boolean contains(BlockPos controller, Direction facing, int width, int length, BlockPos pos) {
        Direction[] across = across(facing);
        int layer = along(facing, pos) - along(facing, controller);
        int a = step(across[0], pos) - step(across[0], controller);
        int b = step(across[1], pos) - step(across[1], controller);
        return layer >= 0 && layer < length && a >= 0 && a < width && b >= 0 && b < width;
    }

    /** How far {@code pos} is along {@code facing}. */
    private static int along(Direction facing, BlockPos pos) {
        return step(facing, pos);
    }

    private static int step(Direction direction, BlockPos pos) {
        return pos.getX() * direction.getStepX() + pos.getY() * direction.getStepY() + pos.getZ() * direction.getStepZ();
    }

    /** Whether two jar states may be one jar: the same block, facing the same way. */
    public static boolean compatible(BlockState a, BlockState b) {
        return a.getBlock() instanceof AetherJarBlock && a.is(b.getBlock())
                && a.getValue(AetherJarBlock.FACING) == b.getValue(AetherJarBlock.FACING);
    }

    /**
     * Works the jars joined to {@code seeds} out afresh. {@code removed} is a jar block being broken (its block already
     * gone, its block entity not yet): it takes its even share of its old jar's charge and leaves the rest behind.
     */
    public static void reform(ServerLevel level, Collection<BlockPos> seeds, @Nullable AetherJarBlockEntity removed) {
        Map<BlockPos, AetherJarBlockEntity> cells = new LinkedHashMap<>();
        Set<BlockPos> oldControllers = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(seeds);
        if (removed != null) {
            pushOldJar(level, removed, oldControllers, queue);
        }
        while (!queue.isEmpty() && cells.size() < MAX_CELLS) {
            BlockPos at = queue.poll();
            if (cells.containsKey(at) || !level.isLoaded(at)) {
                continue;
            }
            BlockState state = level.getBlockState(at);
            if (!(state.getBlock() instanceof AetherJarBlock)
                    || !(level.getBlockEntity(at) instanceof AetherJarBlockEntity jar)) {
                continue;
            }
            cells.put(at.immutable(), jar);
            for (Direction direction : Direction.values()) {
                BlockPos next = at.relative(direction);
                if (!cells.containsKey(next) && compatible(state, level.getBlockState(next))) {
                    queue.add(next);
                }
            }
            pushOldJar(level, jar, oldControllers, queue);
        }

        // share each old jar's charge evenly over its blocks still here (and the one being broken)
        Map<BlockPos, List<AetherJarBlockEntity>> oldJars = new LinkedHashMap<>();
        for (AetherJarBlockEntity jar : cells.values()) {
            oldJars.computeIfAbsent(jar.controllerPos(), k -> new ArrayList<>()).add(jar);
        }
        if (removed != null) {
            oldJars.computeIfAbsent(removed.controllerPos(), k -> new ArrayList<>()).add(removed);
        }
        Long2IntOpenHashMap share = new Long2IntOpenHashMap();
        // old large jars still whole: they keep together, and a new jar can only take one in whole (see fits)
        Long2IntOpenHashMap lockOf = new Long2IntOpenHashMap();
        lockOf.defaultReturnValue(-1);
        List<Integer> lockSizes = new ArrayList<>();
        for (Map.Entry<BlockPos, List<AetherJarBlockEntity>> entry : oldJars.entrySet()) {
            AetherJarBlockEntity controller = removed != null && removed.getBlockPos().equals(entry.getKey()) ? removed
                    : level.getBlockEntity(entry.getKey()) instanceof AetherJarBlockEntity jar ? jar : null;
            int energy = controller == null ? 0 : controller.storedHere();
            List<AetherJarBlockEntity> jars = entry.getValue();
            if (whole(level, controller, jars, removed)) {
                for (AetherJarBlockEntity jar : jars) {
                    lockOf.put(jar.getBlockPos().asLong(), lockSizes.size());
                }
                lockSizes.add(jars.size());
            }
            jars.sort(Comparator.comparingLong(jar -> jar.getBlockPos().asLong()));
            int base = energy / jars.size(), rest = energy % jars.size();
            for (int i = 0; i < jars.size(); i++) {
                share.put(jars.get(i).getBlockPos().asLong(), base + (i < rest ? 1 : 0));
            }
        }
        if (removed != null) {
            removed.becomeJar(null, 1, 1, removed.facing(), share.get(removed.getBlockPos().asLong()));
        }

        // tile each kind and facing again, bottom corner first, biggest jar first
        Map<String, List<BlockPos>> groups = new LinkedHashMap<>();
        for (BlockPos at : cells.keySet()) {
            BlockState state = level.getBlockState(at);
            groups.computeIfAbsent(state.getBlock().getDescriptionId() + "/" + state.getValue(AetherJarBlock.FACING),
                    k -> new ArrayList<>()).add(at);
        }
        int maxWidth = AACommonConfig.JAR_MAX_WIDTH.get(), maxLength = AACommonConfig.JAR_MAX_LENGTH.get();
        for (List<BlockPos> group : groups.values()) {
            Direction facing = level.getBlockState(group.getFirst()).getValue(AetherJarBlock.FACING);
            Direction[] across = across(facing);
            group.sort(Comparator.<BlockPos>comparingInt(p -> along(facing, p))
                    .thenComparingInt(p -> step(across[0], p)).thenComparingInt(p -> step(across[1], p)));
            LongOpenHashSet free = new LongOpenHashSet();
            group.forEach(p -> free.add(p.asLong()));
            for (BlockPos corner : group) {
                if (!free.contains(corner.asLong())) {
                    continue;
                }
                int bestWidth = 1, bestLength = 1, bestVolume = 0;
                for (int width = 1; width <= maxWidth; width++) {
                    int length = 0;
                    while (length < maxLength && layerFree(free, corner, facing, across, width, length)) {
                        length++;
                    }
                    if (length == 0) {
                        break;
                    }
                    while (length > 0 && !fits(lockOf, lockSizes, corner, facing, across, width, length)) {
                        length--;
                    }
                    if (length == 0) {
                        continue;
                    }
                    int volume = width * width * length;
                    if (volume > bestVolume) {
                        bestVolume = volume;
                        bestWidth = width;
                        bestLength = length;
                    }
                }
                form(level, cells, share, free, corner, facing, bestWidth, bestLength);
            }
        }
    }

    /**
     * Whether an old large jar is still all here, so it should keep together: more than one block, none of them the
     * one being broken, and every block still facing the way it was formed.
     */
    private static boolean whole(Level level, @Nullable AetherJarBlockEntity controller, List<AetherJarBlockEntity> jars,
                                 @Nullable AetherJarBlockEntity removed) {
        if (controller == null || controller == removed || controller.volume() <= 1 || jars.size() != controller.volume()
                || jars.contains(removed)) {
            return false;
        }
        BlockState first = level.getBlockState(controller.getBlockPos());
        if (!(first.getBlock() instanceof AetherJarBlock) || first.getValue(AetherJarBlock.FACING) != controller.multiFacing()) {
            return false;
        }
        for (AetherJarBlockEntity jar : jars) {
            if (!compatible(first, level.getBlockState(jar.getBlockPos()))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether a jar from {@code corner} takes every old large jar it touches in whole, as Create's tanks do: jars set
     * beside a large jar don't split it to make another, but can grow it (a layer on top, a wider square round it).
     */
    private static boolean fits(Long2IntOpenHashMap lockOf, List<Integer> lockSizes, BlockPos corner, Direction facing,
                                Direction[] across, int width, int length) {
        if (lockSizes.isEmpty()) {
            return true;
        }
        int[] taken = new int[lockSizes.size()];
        for (int layer = 0; layer < length; layer++) {
            for (int a = 0; a < width; a++) {
                for (int b = 0; b < width; b++) {
                    int lock = lockOf.get(corner.relative(facing, layer).relative(across[0], a).relative(across[1], b).asLong());
                    if (lock >= 0) {
                        taken[lock]++;
                    }
                }
            }
        }
        for (int i = 0; i < taken.length; i++) {
            if (taken[i] != 0 && taken[i] != lockSizes.get(i)) {
                return false;
            }
        }
        return true;
    }

    /** Queues every block of {@code jar}'s old jar, so the whole of it is worked out together. */
    private static void pushOldJar(Level level, AetherJarBlockEntity jar, Set<BlockPos> seen, ArrayDeque<BlockPos> queue) {
        BlockPos controller = jar.controllerPos();
        if (!seen.add(controller)) {
            return;
        }
        AetherJarBlockEntity owner = controller.equals(jar.getBlockPos()) ? jar
                : level.getBlockEntity(controller) instanceof AetherJarBlockEntity found ? found : null;
        if (owner != null && owner.controllerPos().equals(controller)) {
            forEachCell(controller, owner.multiFacing(), owner.width(), owner.length(), queue::add);
        }
    }

    private static boolean layerFree(LongOpenHashSet free, BlockPos corner, Direction facing, Direction[] across,
                                     int width, int layer) {
        for (int a = 0; a < width; a++) {
            for (int b = 0; b < width; b++) {
                if (!free.contains(corner.relative(facing, layer).relative(across[0], a).relative(across[1], b).asLong())) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Makes the blocks from {@code corner} one jar: hands them to it, gives it their charge and sets their states. */
    private static void form(ServerLevel level, Map<BlockPos, AetherJarBlockEntity> cells, Long2IntOpenHashMap share,
                             LongOpenHashSet free, BlockPos corner, Direction facing, int width, int length) {
        Direction[] across = across(facing);
        Direction[] sides = new Direction[4];
        for (int i = 0; i < 4; i++) {
            sides[i] = toWorld(facing, LOCAL_SIDES[i]);
        }
        long energy = 0;
        List<BlockPos> members = new ArrayList<>();
        forEachCell(corner, facing, width, length, members::add);
        for (BlockPos at : members) {
            free.remove(at.asLong());
            energy += share.get(at.asLong());
        }
        AetherJarBlockEntity controller = cells.get(corner);
        long capacity = (long) AetherJarBlockEntity.capacity() * width * width * length;
        controller.becomeJar(null, width, length, facing, (int) Math.min(Math.min(energy, capacity), Integer.MAX_VALUE));
        boolean[] rods = new boolean[width * width];
        for (int a = 0; a < width; a++) {
            for (int b = 0; b < width; b++) {
                BlockPos top = corner.relative(facing, length - 1).relative(across[0], a).relative(across[1], b);
                rods[a * width + b] = AetherJarBlock.rodOn(level.getBlockState(top), level.getBlockState(top.relative(facing)));
            }
        }
        for (int layer = 0; layer < length; layer++) {
            for (int a = 0; a < width; a++) {
                for (int b = 0; b < width; b++) {
                    BlockPos at = corner.relative(facing, layer).relative(across[0], a).relative(across[1], b);
                    AetherJarBlockEntity jar = cells.get(at);
                    if (jar != controller) {
                        jar.becomeJar(corner, 1, 1, facing, 0);
                    }
                    BlockState state = level.getBlockState(at);
                    BlockState placed = state.setValue(AetherJarBlock.TOP, layer == length - 1)
                            .setValue(AetherJarBlock.BOTTOM, layer == 0)
                            .setValue(AetherJarBlock.ROD, rods[a * width + b]);
                    for (int i = 0; i < 4; i++) {
                        placed = placed.setValue(AetherJarBlock.WALLS[i],
                                outside(sides[i], across, a, b, width));
                    }
                    if (placed != state) {
                        level.setBlock(at, placed, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        }
    }

    /** Whether the block at {@code a, b} across its jar has the jar's outside on its {@code side}. */
    private static boolean outside(Direction side, Direction[] across, int a, int b, int width) {
        if (side == across[0]) {
            return a + 1 >= width;
        } else if (side == across[0].getOpposite()) {
            return a == 0;
        } else if (side == across[1]) {
            return b + 1 >= width;
        }
        return b == 0;
    }
}
