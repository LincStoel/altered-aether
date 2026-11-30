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

import com.linc.alteredaether.essence.EssenceRegistries;
import com.linc.alteredaether.worldgen.essence.EssenceField;
import com.linc.alteredaether.worldgen.landmark.Landmark;
import com.linc.alteredaether.worldgen.landmark.LandmarkField;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.Optional;

/**
 * Hangs the essence sources that fall in this chunk: an Essence Channel over a Highlands islet where the chunk holds its
 * cell's spot ({@link EssenceField}), and an Essence Wellspring over each landmark's highest point (its {@code orb}
 * point). Runs last of the decoration, so the trees and everything else on the islet or landmark are in place. A
 * channel hangs {@value #CHANNEL_MIN} to {@value #CHANNEL_MAX} blocks over the solid ground in its own column, seeing
 * through trees and plants (it may sit among the leaves); a wellspring hangs {@value #WELLSPRING_MIN} to
 * {@value #WELLSPRING_MAX} blocks over the highest block of any kind in its own column, leaves and plants included.
 */
public final class EssenceOrbFeature extends Feature<NoneFeatureConfiguration> {
    /** How far above the highest block below it, solid or not, a wellspring hangs. */
    private static final int WELLSPRING_MIN = 2, WELLSPRING_MAX = 6;
    /** How far above the solid ground below it, trees not counted, a channel hangs. */
    private static final int CHANNEL_MIN = 3, CHANNEL_MAX = 5;
    /** How far above where an orb is meant to hang it looks for what stands there; higher up is someone else's. */
    private static final int REACH = 40;
    /** A channel whose islet's top reads this far below the field's estimate has drifted off it: trust the estimate. */
    private static final int MISREAD = 12;

    public EssenceOrbFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        ChunkPos chunk = new ChunkPos(context.origin());
        boolean placed = false;
        EssenceField essence = EssenceField.get(level.getLevel().dimension());
        if (essence != null) {
            int cx = Math.floorDiv(chunk.getMinBlockX(), EssenceField.CELL);
            int cz = Math.floorDiv(chunk.getMinBlockZ(), EssenceField.CELL);
            Optional<EssenceField.Site> site = essence.site(cx, cz);
            if (site.isPresent() && inChunk(chunk, site.get().x(), site.get().z())) {
                int ground = solidGround(level, site.get().x(), site.get().z(), site.get().top() + REACH);
                int rise = CHANNEL_MIN + context.random().nextInt(CHANNEL_MAX - CHANNEL_MIN + 1);
                int y = (ground < site.get().top() - MISREAD ? site.get().top() : ground) + rise;
                placed |= hang(level, new BlockPos(site.get().x(), y, site.get().z()),
                        EssenceRegistries.ESSENCE_CHANNEL.get().defaultBlockState());
                FeatureStats.placed("essence/channel");
            }
        }
        LandmarkField landmarks = LandmarkField.get(level.getLevel().dimension());
        if (landmarks != null) {
            for (Landmark landmark : landmarks.touching(chunk.getMinBlockX(), chunk.getMinBlockZ(),
                    chunk.getMaxBlockX(), chunk.getMaxBlockZ())) {
                for (BlockPos point : landmark.points(Landmark.ORB)) {
                    if (!inChunk(chunk, point.getX(), point.getZ())) {
                        continue;
                    }
                    int below = topBelow(level, point.getX(), point.getZ(), point.getY() + REACH);
                    int rise = WELLSPRING_MIN
                            + context.random().nextInt(WELLSPRING_MAX - WELLSPRING_MIN + 1);
                    int y = (below > level.getMinBuildHeight() ? below : point.getY()) + rise;
                    placed |= hang(level, point.atY(y), EssenceRegistries.ESSENCE_WELLSPRING.get().defaultBlockState());
                    FeatureStats.placed("essence/wellspring");
                }
            }
        }
        return placed;
    }

    private static boolean inChunk(ChunkPos chunk, int x, int z) {
        return x >> 4 == chunk.x && z >> 4 == chunk.z;
    }

    /**
     * The top of the highest block of any kind (not air) in column (x, z) no higher than {@code ceiling}, or the bottom
     * of the world if there is none. Read off the blocks, top down a section at a time past the empty ones, since the
     * world-generation heightmaps still hold the ground as the noise left it: they don't see the landmarks built since,
     * or the trees.
     */
    private static int topBelow(WorldGenLevel level, int x, int z, int ceiling) {
        ChunkAccess access = level.getChunk(x >> 4, z >> 4);
        LevelChunkSection[] sections = access.getSections();
        for (int index = sections.length - 1; index >= 0; index--) {
            LevelChunkSection section = sections[index];
            int base = access.getSectionYFromSectionIndex(index) << 4;
            if (section.hasOnlyAir() || base > ceiling) {
                continue;
            }
            for (int dy = Math.min(15, ceiling - base); dy >= 0; dy--) {
                if (!section.getBlockState(x & 15, dy, z & 15).isAir()) {
                    return base + dy + 1;
                }
            }
        }
        return level.getMinBuildHeight();
    }

    /**
     * The top of the highest solid ground in column (x, z) no higher than {@code ceiling}: the first block down that
     * isn't air, a tree (log or leaves) or something soft like grass, flowers or vines. A liquid's surface counts as
     * ground, so a channel over a pond hangs over the water, not its bed.
     */
    private static int solidGround(WorldGenLevel level, int x, int z, int ceiling) {
        ChunkAccess access = level.getChunk(x >> 4, z >> 4);
        LevelChunkSection[] sections = access.getSections();
        for (int index = sections.length - 1; index >= 0; index--) {
            LevelChunkSection section = sections[index];
            int base = access.getSectionYFromSectionIndex(index) << 4;
            if (section.hasOnlyAir() || base > ceiling) {
                continue;
            }
            for (int dy = Math.min(15, ceiling - base); dy >= 0; dy--) {
                BlockState state = section.getBlockState(x & 15, dy, z & 15);
                if (!state.getFluidState().isEmpty() || state.isSolid() && !state.is(BlockTags.LOGS)
                        && !state.is(BlockTags.LEAVES)) {
                    return base + dy + 1;
                }
            }
        }
        return level.getMinBuildHeight();
    }

    /**
     * Sets the orb at {@code pos}, or the first open block above it, inside the world. Leaves and soft plants count as
     * open, so an orb meant to hang inside a canopy takes the leaf's place rather than climbing out over it.
     */
    private static boolean hang(WorldGenLevel level, BlockPos pos, BlockState orb) {
        int top = level.getMaxBuildHeight() - 1;
        BlockPos at = pos.getY() > top ? pos.atY(top) : pos;
        for (int up = 0; up < 8 && at.getY() <= top; up++, at = at.above()) {
            BlockState state = level.getBlockState(at);
            if (state.isAir() || state.is(BlockTags.LEAVES) || state.canBeReplaced() && state.getFluidState().isEmpty()) {
                return level.setBlock(at, orb, Block.UPDATE_CLIENTS);
            }
        }
        return false;
    }
}
