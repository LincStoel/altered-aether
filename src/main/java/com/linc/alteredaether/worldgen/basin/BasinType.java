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
package com.linc.alteredaether.worldgen.basin;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.config.AACommonConfig;
import com.linc.alteredaether.worldgen.WorldgenConfig;
import com.linc.alteredaether.worldgen.region.BiomeGroups;

import java.util.Set;

/**
 * The kinds of water body, which biomes hold them, and their size ranges in blocks. {@code chance} is the
 * probability that a grid cell over a matching biome holds one, before the config's rarity multiplier.
 */
public enum BasinType {
    POOL("pool", 0.55, 5, 9, 3, 5, Fluid.WATER, "aether_plateau", "flower_bowl"),
    DEEP_LAKE("deep_lake", 0.12, 10, 15, 8, 12, Fluid.WATER, "aether_plateau"),
    CASCADING_LAKE("cascading_lake", 0.7, 7, 12, 4, 7, Fluid.WATER, "cascading_archwood_grove"),
    FROZEN_POOL("frozen_pool", 0.6, 4, 7, 3, 5, Fluid.FROZEN, "frozen_crags"),
    POISON_POOL("poison_pool", 0.5, 4, 8, 3, 5, Fluid.POISON, "vexing_archwood_grove"),
    /**
     * An atoll's lagoon, inside the ring of land the atoll density function builds among the Highlands' islets, over
     * any biome they float over (see {@link #suits}). Double atolls are landmarks on a grid of their own.
     */
    ATOLL_LAGOON("atoll_lagoon", 0.12, 30, 42, 9, 13, Fluid.WATER),
    /**
     * A big lake after the Aether II's: a noise-shaped sheet of water planed into the island, on a grid of its own. The
     * radii bound its outline ({@link LakeShape#radius()}), not the water itself, which mostly stops well short.
     */
    LAKE("lake", 0.8, 85, 130, 8, 14, Fluid.WATER, "aether:skyroot_meadow", "aether:skyroot_grove",
            "aether:skyroot_forest", "aether:skyroot_woodland", "aether_plateau", "cascading_archwood_grove"),
    /** The big lake of the poisonous biomes: the vexing grove, and Deep Aether's yagroot swamp. */
    POISON_LAKE("poison_lake", 0.8, 85, 130, 6, 11, Fluid.POISON, "vexing_archwood_grove",
            "deep_aether:yagroot_swamp"),
    /** A frozen tarn in the crags' valleys: a big lake at a tarn's size, iced over, with a shore of packed ice. */
    FROZEN_LAKE("frozen_lake", 0.8, 28, 46, 5, 9, Fluid.FROZEN, "frozen_crags");

    public enum Fluid {
        WATER,
        /** Water under a sheet of ice. */
        FROZEN,
        /** Deep Aether's poison where it exists, water otherwise. */
        POISON
    }

    private final String configName;
    private final double chance;
    final int minRadius, maxRadius, minDepth, maxDepth;
    private final Fluid fluid;
    private final Set<String> biomes;

    BasinType(String configName, double chance, int minRadius, int maxRadius, int minDepth, int maxDepth, Fluid fluid,
              String... biomes) {
        this.configName = configName;
        this.chance = chance;
        this.minRadius = minRadius;
        this.maxRadius = maxRadius;
        this.minDepth = minDepth;
        this.maxDepth = maxDepth;
        this.fluid = fluid;
        this.biomes = java.util.Arrays.stream(biomes).map(b -> b.contains(":") ? b : AlteredAether.MOD_ID + ":" + b)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public Fluid fluid() {
        return fluid;
    }

    /** Built by the atoll density function on the atoll grid, rather than carved into the terrain. */
    public boolean atollShaped() {
        return this == ATOLL_LAGOON;
    }

    /** One of the big lakes, shaped by a {@link LakeShape} on the lake grid. */
    public boolean lake() {
        return this == LAKE || this == POISON_LAKE || this == FROZEN_LAKE;
    }

    boolean suits(String biome) {
        if (this == ATOLL_LAGOON) {
            return BiomeGroups.HIGHLANDS.classify(biome) == 1;
        }
        return biomes.contains(biome);
    }

    /** This type's chance per cell, with the config's enable switch and rarity multiplier applied. */
    double chance() {
        if (!WorldgenConfig.get(AACommonConfig.BASIN_ENABLED.get(configName))) {
            return 0;
        }
        return chance / WorldgenConfig.get(AACommonConfig.BASIN_RARITY.get(configName));
    }
}
