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
import com.linc.alteredaether.worldgen.AABiomes;
import com.linc.alteredaether.worldgen.basin.BasinField;
import com.linc.alteredaether.worldgen.basin.RiverField;
import com.linc.alteredaether.worldgen.basin.RiverSite;
import com.linc.alteredaether.worldgen.grove.GrovePalette;
import com.linc.alteredaether.registry.AARegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.KelpBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

import java.util.List;

/**
 * Fills the channels the carve cut for the rivers ({@link RiverField}): water up to each reach's level, falls where
 * the reaches step down, and the ends spilling over the island's edge. Then the dressing: a bed of mud, shores of mud
 * and grass, banks built up where the plan asks, ice on the still water of the cold biomes, seagrass, kelp and lily
 * pads, and boulders along the banks.
 *
 * <p>Everything is worked out from the plan and the terrain the carve left, never from what a neighbouring chunk has
 * placed, so the chunks agree whatever order they run in. Only the chunk's own columns are written, but for the
 * boulders, which are placed whole by the chunk their centre lies in.
 */
public final class RiverFillFeature extends Feature<NoneFeatureConfiguration> {
    private static final TagKey<Block> AETHER_DIRT =
            TagKey.create(net.minecraft.core.registries.Registries.BLOCK, ResourceLocation.parse("aether:aether_dirt"));
    private static final long SHORE_SALT = 0x4F1BBCDCBFA53E0BL, MEADOW_SALT = 0x2F3B7A1C9D4E6F81L,
            LILY_SALT = 0x6C8E9CF570932BD5L, BOULDER_SALT = 0x1F83D9ABFB41BD6BL;
    /** A shore runs this far from the water at most, and at least {@link #SHORE_MIN}. */
    private static final double SHORE_MIN = 1, SHORE_MAX = 3.5;
    /** How far over the water the feature looks for a bank's top. */
    private static final int BANK_LOOK = 6;
    /** The chance of a shore boulder at each sample of an arm (four blocks apart): one every 32 blocks or so. */
    private static final float BOULDER_CHANCE = 0.125f;
    /** The share of the shore boulders that are sylicite, as in the lakes; the rest are the Plateau's own. */
    private static final float SYLICITE_SHARE = 0.25f;
    /** The share of shore boulders set half in the water at the bank's foot. */
    private static final float SUNK_SHARE = 0.2f;
    /**
     * A bed built where the island has none joins the ground if that lies within this many blocks under it, and
     * otherwise hangs as a slab this thick: the least at the channel's sides, the most under its middle.
     */
    private static final int UNDERPIN_REACH = 16, UNDERPIN_MIN = 2, UNDERPIN_MAX = 5;

    public RiverFillFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        ChunkPos chunk = new ChunkPos(context.origin());
        List<RiverSite> rivers = riversInChunk(level, chunk);
        if (rivers.isEmpty()) {
            return false;
        }
        long start = System.nanoTime();
        Plan plan = new Plan(level, chunk, rivers);
        boolean placed = false;
        if (plan.any) {
            Palette palette = new Palette();
            BasinField basins = BasinField.get(level.getLevel().dimension());
            RandomSource random = context.random();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    int i = Plan.index(lx, lz);
                    if (!plan.touched[i]) {
                        continue;
                    }
                    int x = chunk.getMinBlockX() + lx, z = chunk.getMinBlockZ() + lz;
                    if (plan.wet[i]) {
                        placed |= water(level, plan, palette, basins, random, x, z, lx, lz, pos);
                    } else {
                        placed |= bank(level, plan, palette, basins, x, z, i, pos);
                    }
                }
            }
            placed |= boulders(level, chunk, rivers, palette);
            placed |= fountains(level, chunk, rivers);
        }
        FeatureStats.timed("river_fill", System.nanoTime() - start);
        return placed;
    }

    /** The rivers and the Highlands' creeks reaching into a chunk. */
    public static List<RiverSite> riversInChunk(WorldGenLevel level, ChunkPos chunk) {
        RiverField rivers = RiverField.get(level.getLevel().dimension());
        com.linc.alteredaether.worldgen.basin.CreekField creeks =
                com.linc.alteredaether.worldgen.basin.CreekField.get(level.getLevel().dimension());
        if (rivers == null && creeks == null) {
            return List.of();
        }
        List<RiverSite> found = new java.util.ArrayList<>(1);
        if (rivers != null) {
            found.addAll(rivers.riversInChunk(chunk.x, chunk.z));
        }
        if (creeks != null) {
            found.addAll(creeks.riversInChunk(chunk.x, chunk.z));
        }
        return found;
    }

    // ------------------------------------------------------------------------------------------------ plan --

    /** The river's plan for the chunk's columns and a ring of one round them, with which of them hold water. */
    private static final class Plan {
        static final int SIZE = 18;
        final boolean[] touched = new boolean[SIZE * SIZE], wet = new boolean[SIZE * SIZE],
                holds = new boolean[SIZE * SIZE], still = new boolean[SIZE * SIZE], levee = new boolean[SIZE * SIZE],
                plain = new boolean[SIZE * SIZE], spill = new boolean[SIZE * SIZE];
        final int[] level = new int[SIZE * SIZE], bed = new int[SIZE * SIZE];
        final double[] edge = new double[SIZE * SIZE], depth = new double[SIZE * SIZE], across = new double[SIZE * SIZE],
                half = new double[SIZE * SIZE];
        boolean any;

        Plan(WorldGenLevel level, ChunkPos chunk, List<RiverSite> rivers) {
            RiverSite.Column column = new RiverSite.Column();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int lx = -1; lx <= 16; lx++) {
                for (int lz = -1; lz <= 16; lz++) {
                    int x = chunk.getMinBlockX() + lx, z = chunk.getMinBlockZ() + lz;
                    int i = index(lx, lz);
                    for (RiverSite river : rivers) {
                        if (river.column(x, z, column)) {
                            touched[i] = true;
                            wet[i] = column.wet;
                            this.level[i] = column.level;
                            bed[i] = column.bed;
                            edge[i] = column.edge;
                            depth[i] = column.depth;
                            across[i] = column.across;
                            half[i] = column.half;
                            still[i] = column.still;
                            levee[i] = column.levee;
                            plain[i] = river.style().plain();
                            spill[i] = column.spill;
                            break;
                        }
                    }
                    // Every column of the channel holds water: where the island has no bed under it, the fill builds
                    // one (see underpin), so that is known from the plan alone, the same whichever chunk asks. Only
                    // past the lip at an edge does the water go where the ground does, so it pours off there.
                    if (wet[i]) {
                        holds[i] = !spill[i] || solid(level.getBlockState(pos.set(x, bed[i], z)));
                        any = true;
                    } else if (touched[i] && lx >= 0 && lx < 16 && lz >= 0 && lz < 16) {
                        any = true;
                    }
                }
            }
        }

        static int index(int lx, int lz) {
            return (lx + 1) * SIZE + lz + 1;
        }
    }

    // ----------------------------------------------------------------------------------------------- water --

    private static boolean water(WorldGenLevel level, Plan plan, Palette palette, BasinField basins,
                                 RandomSource random, int x, int z, int lx, int lz, BlockPos.MutableBlockPos pos) {
        int i = Plan.index(lx, lz);
        if (!plan.holds[i]) {
            return false;
        }
        int surface = plan.level[i], bed = plan.bed[i];
        if (!plan.spill[i]) {
            underpin(level, plan, palette, x, z, i, pos);
        }
        boolean frozen = plan.still[i] && cold(level.getBiome(pos.set(x, surface, z)));
        BlockState water = Blocks.WATER.defaultBlockState();
        for (int y = bed + 1; y <= surface; y++) {
            BlockState there = level.getBlockState(pos.set(x, y, z));
            if (!there.isAir() && !there.canBeReplaced()) {
                // Something solid stands in the channel (a neighbour's boulder or tree roots): leave it.
                continue;
            }
            level.setBlock(pos, frozen && y == surface ? Blocks.ICE.defaultBlockState() : water, Block.UPDATE_CLIENTS);
        }
        // The bed: mud over the soil and stone it was cut into.
        BlockState ground = level.getBlockState(pos.set(x, bed, z));
        // A creek's is plain earth.
        BlockState bedding = plan.plain[i] ? palette.dirt : palette.mud;
        if (soil(ground) || stone(ground)) {
            level.setBlock(pos, bedding, Block.UPDATE_CLIENTS);
            if (soil(level.getBlockState(pos.set(x, bed - 1, z)))) {
                level.setBlock(pos, bedding, Block.UPDATE_CLIENTS);
            }
        }
        // Wake the water wherever it stands beside open air that nothing will fill: over a fall, past the edge, or
        // over a low bank, so it runs on at once instead of waiting, frozen in place, for something to disturb it.
        for (int y = surface; y > bed; y--) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int ni = Plan.index(lx + side.getStepX(), lz + side.getStepZ());
                if (plan.holds[ni] && plan.level[ni] >= y) {
                    continue;
                }
                if (level.getBlockState(pos.set(x + side.getStepX(), y, z + side.getStepZ())).isAir()) {
                    level.scheduleTick(pos.set(x, y, z), Fluids.WATER, 0);
                    FeatureStats.placed("river_spill");
                    break;
                }
            }
        }
        plants(level, plan, basins, random, x, z, i, frozen, pos);
        FeatureStats.placed("river_column");
        return true;
    }

    /**
     * Builds the bed where the island has none under the channel (a hole, a cave, an overhang, thin ground at a creek's
     * grown tongue): rock from the bed down to the first ground under it, or, where there is none near, a slab hanging
     * a few blocks under the bed, thickest under the middle. Only open blocks are filled, in the column's own chunk.
     */
    private static void underpin(WorldGenLevel level, Plan plan, Palette palette, int x, int z, int i,
                                 BlockPos.MutableBlockPos pos) {
        int bed = plan.bed[i];
        if (solid(level.getBlockState(pos.set(x, bed, z)))) {
            return;
        }
        double middle = 1 - Math.max(0, Math.min(1, plan.across[i]));
        int slab = UNDERPIN_MIN + (int) Math.round((UNDERPIN_MAX - UNDERPIN_MIN) * middle);
        // Down to the ground if it lies close; otherwise a slab of its own.
        int ground = Integer.MIN_VALUE;
        for (int y = bed - 1; y >= bed - UNDERPIN_REACH; y--) {
            if (solid(level.getBlockState(pos.set(x, y, z)))) {
                ground = y;
                break;
            }
        }
        int bottom = ground != Integer.MIN_VALUE ? ground + 1 : bed - slab + 1;
        for (int y = bed; y >= bottom; y--) {
            BlockState there = level.getBlockState(pos.set(x, y, z));
            if (there.isAir() || there.canBeReplaced() || !there.getFluidState().isEmpty()) {
                level.setBlock(pos, palette.rock, Block.UPDATE_CLIENTS);
            }
        }
        FeatureStats.placed("river_underpin");
    }

    /** Seagrass in meadows over the bed, kelp in the deep middle of the wide reaches, lily pads on the still water. */
    private static void plants(WorldGenLevel level, Plan plan, BasinField basins, RandomSource random, int x, int z,
                               int i, boolean frozen, BlockPos.MutableBlockPos pos) {
        int surface = plan.level[i], floor = plan.bed[i];
        int depth = surface - floor;
        if (depth < 2 || !solid(level.getBlockState(pos.set(x, floor, z)))
                || !level.getBlockState(pos.set(x, floor + 1, z)).is(Blocks.WATER)) {
            return;
        }
        double meadow = basins == null ? 0 : basins.noise(MEADOW_SALT, x, z, 7);
        float roll = random.nextFloat();
        boolean plain = plan.plain[i];
        if (!plain && depth >= 7 && plan.half[i] >= 6 && plan.across[i] < 0.34 && roll < 0.08f) {
            int height = 2 + random.nextInt(depth - 3);
            for (int k = 1; k < height; k++) {
                level.setBlock(pos.set(x, floor + k, z), Blocks.KELP_PLANT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(pos.set(x, floor + height, z), Blocks.KELP.defaultBlockState()
                    .setValue(KelpBlock.AGE, random.nextInt(20)), Block.UPDATE_CLIENTS);
            FeatureStats.placed("river_kelp");
        } else if (depth >= 3 && meadow > 0 && roll < 0.22f) {
            level.setBlock(pos.set(x, floor + 1, z), Blocks.TALL_SEAGRASS.defaultBlockState()
                    .setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS);
            level.setBlock(pos.set(x, floor + 2, z), Blocks.TALL_SEAGRASS.defaultBlockState()
                    .setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        } else if (roll < (meadow > 0 ? 0.65f : 0.25f)) {
            level.setBlock(pos.set(x, floor + 1, z), Blocks.SEAGRASS.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // Lily pads float in patches on still, open water, never over ice or a fall.
        if (!plain && !frozen && plan.still[i] && plan.across[i] < 0.85
                && (basins == null ? 1 : basins.noise(LILY_SALT, x, z, 9)) > 0.35 && random.nextFloat() < 0.18f
                && level.getBlockState(pos.set(x, surface + 1, z)).isAir()) {
            level.setBlock(pos, Blocks.LILY_PAD.defaultBlockState(), Block.UPDATE_CLIENTS);
            FeatureStats.placed("river_lily");
        }
    }

    // ----------------------------------------------------------------------------------------------- banks --

    /** A column beside the water: built up into a levee where the plan asks, and dressed as shore. */
    private static boolean bank(WorldGenLevel level, Plan plan, Palette palette, BasinField basins, int x, int z,
                                int i, BlockPos.MutableBlockPos pos) {
        int water = plan.level[i];
        double edge = plan.edge[i];
        double reach = SHORE_MIN + (SHORE_MAX - SHORE_MIN) * 0.5
                * (1 + (basins == null ? 0 : basins.noise(SHORE_SALT, x, z, 6)));
        if (edge > Math.max(reach, plan.levee[i] ? 2.5 : 0)) {
            return false;
        }
        int top = Integer.MIN_VALUE;
        for (int y = water + BANK_LOOK; y >= water - 4; y--) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (solid(state)) {
                top = y;
                break;
            }
        }
        boolean placed = false;
        // A levee holds the water where the bank stands a block or two short of it.
        if (plan.levee[i] && edge <= 2.5 && top != Integer.MIN_VALUE && top < water && water - top <= 3) {
            for (int y = top + 1; y <= water; y++) {
                if (level.getBlockState(pos.set(x, y, z)).isAir()) {
                    level.setBlock(pos, y == water ? palette.grass : palette.dirt, Block.UPDATE_CLIENTS);
                }
            }
            top = water;
            placed = true;
            FeatureStats.placed("river_levee");
        }
        if (top == Integer.MIN_VALUE || top < water - 1 || edge > reach) {
            return placed;
        }
        // The shore: mud at the water's edge giving way to grass, in patches.
        BlockState ground = level.getBlockState(pos.set(x, top, z));
        if (!soil(ground)) {
            return placed;
        }
        double patch = basins == null ? 0 : basins.noise(SHORE_SALT + 1, x, z, 4);
        // A creek's grass runs right down to the water.
        boolean mud = !plan.plain[i] && (edge < 1.2 ? patch > -0.6 : patch > 0.1 + 0.25 * (edge - 1.2));
        // In the cold the snow keeps the shore, but for the mud at the water's edge.
        if (!mud && cold(level.getBiome(pos.set(x, top, z)))) {
            return placed;
        }
        if (mud && level.getBlockState(pos.set(x, top + 1, z)).canBeReplaced()) {
            level.setBlock(pos.set(x, top + 1, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(pos.set(x, top, z), mud ? palette.mud : palette.grass, Block.UPDATE_CLIENTS);
        if (mud && soil(level.getBlockState(pos.set(x, top - 1, z)))) {
            level.setBlock(pos, palette.mud, Block.UPDATE_CLIENTS);
        }
        FeatureStats.placed(mud ? "river_mud" : "river_grass");
        return true;
    }

    // -------------------------------------------------------------------------------------------- boulders --

    /**
     * Boulders along the banks, about one every 32 blocks of each arm, on alternate sides: mostly the Plateau's
     * holystone, now and then sylicite as in the lakes, and some set half in the water at the bank's foot. Each is
     * drawn from its own seeded source and placed whole by the chunk its centre falls in.
     */
    private static boolean boulders(WorldGenLevel level, ChunkPos chunk, List<RiverSite> rivers, Palette palette) {
        boolean placed = false;
        double minX = chunk.getMinBlockX() - 12, maxX = chunk.getMaxBlockX() + 12;
        double minZ = chunk.getMinBlockZ() - 12, maxZ = chunk.getMaxBlockZ() + 12;
        for (RiverSite river : rivers) {
            if (river.style().plain()) {
                continue;
            }
            List<RiverSite.Arm> arms = river.arms();
            for (int a = 0; a < arms.size(); a++) {
                RiverSite.Arm arm = arms.get(a);
                int count = 0;
                for (int s = 2; s + 1 < arm.grounded(); s++) {
                    RandomSource random = new XoroshiroRandomSource(BasinField.mix(river.salt() ^ BOULDER_SALT
                            ^ (a * 0x9E3779B97F4A7C15L + s)));
                    if (random.nextFloat() >= BOULDER_CHANCE) {
                        continue;
                    }
                    int side = count++ % 2 == 0 ? 1 : -1;
                    double x = arm.x(s), z = arm.z(s);
                    if (x < minX || x > maxX || z < minZ || z > maxZ) {
                        continue;
                    }
                    double dx = arm.x(s + 1) - arm.x(s - 1), dz = arm.z(s + 1) - arm.z(s - 1);
                    double len = Math.max(1e-6, Math.hypot(dx, dz));
                    boolean sylicite = random.nextFloat() < SYLICITE_SHARE;
                    boolean sunk = random.nextFloat() < SUNK_SHARE;
                    int radius = sylicite ? 1 + random.nextInt(2) : 2 + random.nextInt(2);
                    double out = sunk ? arm.half(s) + 0.5 : arm.half(s) + 1.5 + radius;
                    int bx = (int) Math.floor(x - dz / len * side * out), bz = (int) Math.floor(z + dx / len * side * out);
                    int water = sunk ? arm.level(s) - 2 : arm.level(s);
                    placed |= LakeBoulders.shore(level, chunk, water,
                            sylicite ? at -> palette.sylicite : at -> palette.boulder(random), random, bx, bz, radius,
                            sylicite ? "river_sylicite" : "river_boulder");
                }
            }
        }
        return placed;
    }

    /**
     * A creek pond's fountain: a single source hanging over the pond's middle, pouring a thin column of water straight
     * down into it. A source with open air under it only flows down, so the column stays one block across.
     */
    private static boolean fountains(WorldGenLevel level, ChunkPos chunk, List<RiverSite> rivers) {
        boolean placed = false;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (RiverSite river : rivers) {
            int height = river.style().fountain();
            RiverSite.Pool pond = river.spring();
            if (height <= 0 || pond.x() >> 4 != chunk.x || pond.z() >> 4 != chunk.z) {
                continue;
            }
            if (!level.getBlockState(pos.set(pond.x(), pond.level(), pond.z())).is(Blocks.WATER)) {
                continue;
            }
            boolean clear = true;
            for (int y = pond.level() + 1; y <= pond.level() + height; y++) {
                clear &= level.getBlockState(pos.set(pond.x(), y, pond.z())).isAir();
            }
            if (!clear) {
                continue;
            }
            level.setBlock(pos.set(pond.x(), pond.level() + height, pond.z()), Blocks.WATER.defaultBlockState(),
                    Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, Fluids.WATER, 0);
            FeatureStats.placed("creek_fountain");
            placed = true;
        }
        return placed;
    }

    // ---------------------------------------------------------------------------------------------- blocks --

    /** The blocks a river is dressed in, looked up once per chunk. */
    private static final class Palette {
        final BlockState mud, dirt, grass, sylicite, rock;
        final BlockState holystone, mossy, icestone;

        Palette() {
            Block deepMud = WorldgenConfig.get(AACommonConfig.COMPAT_ENABLED.get("deep_aether"))
                    ? block("deep_aether:aether_mud", null) : null;
            dirt = GrovePalette.natural(block("aether:aether_dirt", Blocks.DIRT).defaultBlockState());
            mud = deepMud != null ? GrovePalette.natural(deepMud.defaultBlockState()) : dirt;
            grass = GrovePalette.natural(block("aether:aether_grass_block", Blocks.GRASS_BLOCK).defaultBlockState());
            sylicite = AARegistries.SYLICITE.natural.block().get().defaultBlockState();
            holystone = doubleDrops(block("aether:holystone", Blocks.STONE).defaultBlockState());
            mossy = doubleDrops(block("aether:mossy_holystone", Blocks.MOSSY_COBBLESTONE).defaultBlockState());
            icestone = block("aether:icestone", Blocks.PACKED_ICE).defaultBlockState();
            rock = holystone;
        }

        /** The Plateau's boulder mix, block by block: holystone 4, mossy holystone 3, icestone 1. */
        BlockState boulder(RandomSource random) {
            int roll = random.nextInt(8);
            return roll < 4 ? holystone : roll < 7 ? mossy : icestone;
        }

        private static BlockState doubleDrops(BlockState state) {
            for (Property<?> property : state.getProperties()) {
                if (property.getName().equals("double_drops") && property instanceof BooleanProperty flag) {
                    return state.setValue(flag, true);
                }
            }
            return state;
        }
    }

    private static boolean cold(Holder<Biome> biome) {
        return biome.is(AABiomes.FROZEN_CRAGS) || biome.is(AABiomes.SKY_TUNDRA);
    }

    private static boolean solid(BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && !state.canBeReplaced();
    }

    private static boolean soil(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(AETHER_DIRT) || state.is(Blocks.SNOW_BLOCK);
    }

    private static boolean stone(BlockState state) {
        return state.is(BlockTags.BASE_STONE_OVERWORLD) || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath()
                .contains("holystone");
    }

    private static Block block(String id, Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(fallback);
    }
}
