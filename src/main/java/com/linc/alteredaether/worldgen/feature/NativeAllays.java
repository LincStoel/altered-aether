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

import com.linc.alteredaether.config.AACommonConfig;
import com.linc.alteredaether.worldgen.WorldgenConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.level.WorldGenLevel;

/**
 * Allays are native to the Aether: they gather round its crystal trees. When one grows at world generation (the tree
 * on a crystal island, or now and then a young crystal tree in a Skyroot Cathedral crystal colony), a few allays are
 * put in the air among its branches. Allays are creatures, which never despawn, so a tree keeps the ones it was
 * given; more are raised the vanilla way. {@code features.familiar_density} scales the group, and 0 turns them off.
 *
 * <p>Only called once a crystal tree has actually grown, which is rare, so it costs nothing in an ordinary chunk.
 */
public final class NativeAllays {
    /** How far from the trunk, across, an allay may hover. */
    private static final int SPREAD = 3;
    /** The allays hover this many blocks above the foot of the trunk, up to {@code RISE + 4}: round the crown. */
    private static final int RISE = 2;
    /** Spots tried for each allay before it is left out. */
    private static final int TRIES = 8;

    /**
     * Puts {@code count} allays (scaled by the config) in open air round a crystal tree whose trunk stands on
     * {@code foot}. Returns how many were placed.
     */
    public static int around(WorldGenLevel level, RandomSource random, BlockPos foot, int count) {
        double wanted = count * WorldgenConfig.get(AACommonConfig.FAMILIAR_DENSITY);
        int n = (int) wanted + (random.nextDouble() < wanted - (int) wanted ? 1 : 0);
        int placed = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < n; i++) {
            for (int t = 0; t < TRIES; t++) {
                pos.set(foot.getX() + random.nextInt(SPREAD * 2 + 1) - SPREAD,
                        foot.getY() + RISE + random.nextInt(5),
                        foot.getZ() + random.nextInt(SPREAD * 2 + 1) - SPREAD);
                if (level.getBlockState(pos).isAir() && spawn(level, random, pos)) {
                    placed++;
                    break;
                }
            }
        }
        if (placed > 0) {
            FeatureStats.placed("native_allays");
        }
        return placed;
    }

    private static boolean spawn(WorldGenLevel level, RandomSource random, BlockPos pos) {
        Allay allay = EntityType.ALLAY.create(level.getLevel());
        if (allay == null) {
            return false;
        }
        allay.moveTo(pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, random.nextFloat() * 360f, 0f);
        if (!level.noCollision(allay)) {
            allay.discard();
            return false;
        }
        allay.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.CHUNK_GENERATION, null);
        allay.setPersistenceRequired();
        level.addFreshEntity(allay);
        return true;
    }

    private NativeAllays() {
    }
}
