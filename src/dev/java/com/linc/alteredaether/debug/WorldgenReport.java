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
package com.linc.alteredaether.debug;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.worldgen.basin.BasinField;
import com.linc.alteredaether.worldgen.basin.BasinSite;
import com.linc.alteredaether.worldgen.density.RegionBinding;
import com.linc.alteredaether.worldgen.landmark.LandmarkField;
import com.linc.alteredaether.worldgen.sea.CloudSea;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Samples a world's Aether without generating chunks: which biome sits where, how much of the area our region
 * covers, and what the terrain column looks like under each biome. Landforms show up as differences between biomes:
 * crags and peaks reach higher and fill more of their column, the plateau is high and flat, the rift is more often
 * empty.
 */
public final class WorldgenReport {
    private static final class Stats {
        int samples;
        int inRegion;
        double maskSum;
        int columnsWithLand;
        long solidBlocks;
        long topSum;
        int topMin = Integer.MAX_VALUE;
        int topMax = Integer.MIN_VALUE;
        int probeLand;
        long probeTopSum;
        long probeSolid;
    }

    /**
     * @param radius blocks from the origin to sample out to
     * @param step   blocks between samples
     */
    public static List<String> run(ServerLevel level, int originX, int originZ, int radius, int step) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState random = level.getChunkSource().randomState();
        Map<String, Stats> byBiome = new TreeMap<>();
        Stats all = new Stats();
        int minY = level.getMinBuildHeight();
        DensityFunction probe = probe(level, random, "terrain/crags");
        // The Highlands: columns with an islet over the floor, by what lies beneath (sky, the plateau, other land).
        int floor = minY < 0 ? 140 : 136;
        long[] islets = new long[3], columns = new long[3];

        for (int x = originX - radius; x <= originX + radius; x += step) {
            for (int z = originZ - radius; z <= originZ + radius; z += step) {
                Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x),
                        QuartPos.fromBlock(64), QuartPos.fromBlock(z), random.sampler());
                String id = biome.unwrapKey().map(ResourceKey::location).map(Object::toString).orElse("?");
                Stats stats = byBiome.computeIfAbsent(id, k -> new Stats());
                double mask = RegionBinding.maskAt(level, x, z);

                NoiseColumn column = generator.getBaseColumn(x, z, level, random);
                int solid = 0, top = Integer.MIN_VALUE;
                for (int y = minY; y < minY + level.getHeight(); y++) {
                    if (!column.getBlock(y).isAir() && column.getBlock(y).getFluidState().isEmpty()) {
                        solid++;
                        top = y;
                    }
                }
                int probeSolid = 0, probeTop = Integer.MIN_VALUE;
                if (probe != null) {
                    for (int y = minY; y < minY + level.getHeight(); y += 2) {
                        if (probe.compute(new DensityFunction.SinglePointContext(x, y, z)) > 0) {
                            probeSolid += 2;
                            probeTop = y;
                        }
                    }
                }
                boolean high = false, low = false;
                for (int y = minY; y < minY + level.getHeight(); y++) {
                    if (!column.getBlock(y).isAir()) {
                        if (y >= floor) {
                            high = true;
                        } else {
                            low = true;
                        }
                    }
                }
                int under = !low ? 0 : id.equals("altered_aether:aether_plateau") ? 1 : 2;
                columns[under]++;
                if (high) {
                    islets[under]++;
                }
                for (Stats s : new Stats[]{stats, all}) {
                    if (probeSolid > 0) {
                        s.probeLand++;
                        s.probeSolid += probeSolid;
                        s.probeTopSum += probeTop;
                    }
                    s.samples++;
                    s.maskSum += mask;
                    if (mask > 0) {
                        s.inRegion++;
                    }
                    if (solid > 0) {
                        s.columnsWithLand++;
                        s.solidBlocks += solid;
                        s.topSum += top;
                        s.topMin = Math.min(s.topMin, top);
                        s.topMax = Math.max(s.topMax, top);
                    }
                }
            }
        }

        List<String> lines = new ArrayList<>();
        lines.add(String.format("Worldgen report for %s around (%d, %d), radius %d, step %d: %d samples, %.1f%% in "
                        + "Altered Aether's region", level.dimension().location(), originX, originZ, radius, step,
                all.samples, 100.0 * all.inRegion / all.samples));
        lines.add(String.format("%-44s %7s %8s %5s %7s %9s %13s   %s", "biome", "share", "inRegion", "mask", "land",
                "solid/col", "top avg[min,max]", "crag tier alone: land solid/col top"));
        byBiome.forEach((id, s) -> lines.add(String.format("%-44s %6.2f%% %7.0f%% %5.2f %6.0f%% %9.1f %6.0f [%d,%d]   %5.0f%% %5.1f %4.0f",
                id, 100.0 * s.samples / all.samples, 100.0 * s.inRegion / s.samples, s.maskSum / s.samples,
                100.0 * s.columnsWithLand / s.samples,
                s.columnsWithLand == 0 ? 0 : (double) s.solidBlocks / s.columnsWithLand,
                s.columnsWithLand == 0 ? 0 : (double) s.topSum / s.columnsWithLand,
                s.columnsWithLand == 0 ? 0 : s.topMin, s.columnsWithLand == 0 ? 0 : s.topMax,
                100.0 * s.probeLand / s.samples, s.probeLand == 0 ? 0 : (double) s.probeSolid / s.probeLand,
                s.probeLand == 0 ? 0 : (double) s.probeTopSum / s.probeLand)));
        lines.add(String.format("Highlands: islets over %.2f%% of open sky, %.2f%% of the plateau, %.2f%% of other land",
                100.0 * islets[0] / Math.max(1, columns[0]), 100.0 * islets[1] / Math.max(1, columns[1]),
                100.0 * islets[2] / Math.max(1, columns[2])));
        String climate = System.getProperty("altered_aether.report.climate", "");
        if (!climate.isEmpty()) {
            climateDump(level, originX, originZ, radius, Math.max(1, step / 4), java.nio.file.Path.of(climate), lines);
        }
        basinSurvey(level, originX, originZ, radius, lines);
        riverSurvey(level, originX, originZ, radius, lines);
        seaSurvey(level, originX, originZ, radius, step, lines);
        landmarkSurvey(level, originX, originZ, radius, lines);
        String loot = System.getProperty("altered_aether.report.loot", "");
        if (net.neoforged.fml.ModList.get().isLoaded("integrated_aether") && !loot.equals("false")) {
            // on the server thread: loot may make explorer maps, whose structure search isn't thread-safe
            level.getServer().submit(() -> lootCheck(level, !loot.equals("trials"), lines)).join();
        }
        String clearance = System.getProperty("altered_aether.report.clearance", "");
        if (!clearance.isBlank()) {
            clearanceSurvey(level, Integer.parseInt(clearance.trim()), lines);
            if (net.neoforged.fml.ModList.get().isLoaded("integrated_aether")) {
                outpostTerrain(level, 4 * Integer.parseInt(clearance.trim()), lines);
                outpostWindows(level, Integer.parseInt(clearance.trim()), lines);
            }
        }
        if (Boolean.getBoolean("altered_aether.report.structures")) {
            structureHeights(level, originX, originZ, lines);
        }
        lines.forEach(AlteredAether.LOGGER::info);
        return lines;
    }

    /**
     * Writes the position, climate (t, h, c, e, w) and biome at every in-region sample to a CSV, at a finer step than
     * the column survey since it generates nothing. For sizing BiomeTable's windows against the real distribution, and
     * measuring patch sizes from the positions.
     */
    private static void climateDump(ServerLevel level, int originX, int originZ, int radius, int step,
                                    java.nio.file.Path out, List<String> lines) {
        var sampler = level.getChunkSource().randomState().sampler();
        var biomes = level.getChunkSource().getGenerator().getBiomeSource();
        StringBuilder csv = new StringBuilder("x,z,t,h,c,e,w,biome\n");
        int rows = 0;
        for (int x = originX - radius; x <= originX + radius; x += step) {
            for (int z = originZ - radius; z <= originZ + radius; z += step) {
                if (RegionBinding.maskAt(level, x, z) <= 0) {
                    continue;
                }
                var p = sampler.sample(QuartPos.fromBlock(x), QuartPos.fromBlock(64), QuartPos.fromBlock(z));
                String biome = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(64),
                        QuartPos.fromBlock(z), sampler).unwrapKey().map(k -> k.location().getPath()).orElse("?");
                csv.append(String.format(java.util.Locale.ROOT, "%d,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%s%n", x, z,
                        Climate.unquantizeCoord(p.temperature()), Climate.unquantizeCoord(p.humidity()),
                        Climate.unquantizeCoord(p.continentalness()), Climate.unquantizeCoord(p.erosion()),
                        Climate.unquantizeCoord(p.weirdness()), biome));
                rows++;
            }
        }
        try {
            java.nio.file.Files.writeString(out, csv);
            lines.add(String.format("Climate: %d in-region samples at step %d written to %s", rows, step,
                    out.toAbsolutePath()));
        } catch (java.io.IOException e) {
            lines.add("Climate: could not write " + out + ": " + e);
        }
    }

    /**
     * The nearest of each Aether, Deep Aether and Integrated Aether structure, with its type (the Aether's own, or a
     * mod's rebuild) and its bounding box against the ground under its centre: a check that the tall-Aether height
     * remap puts structures where they belong. Only structure starts are generated, never whole chunks.
     */
    private static void structureHeights(ServerLevel level, int originX, int originZ, List<String> lines) {
        var registry = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState random = level.getChunkSource().randomState();
        lines.add(String.format("%-80s %-22s %-14s %s", "structure (type)", "at", "box y", "ground under centre"));
        registry.holders().filter(h -> {
            String ns = h.key().location().getNamespace();
            return ns.equals("aether") || ns.equals("deep_aether") || ns.equals("altered_aether")
                    || ns.equals("integrated_aether");
        }).sorted(java.util.Comparator.comparing(h -> h.key().location().toString())).forEach(holder -> {
            long searchStart = System.nanoTime();
            var found = generator.findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(holder),
                    new net.minecraft.core.BlockPos(originX, 64, originZ), 160, false);
            AlteredAether.LOGGER.info("Structure report: {} searched in {} s", holder.key().location(),
                    String.format("%.1f", (System.nanoTime() - searchStart) / 1e9));
            String id = holder.key().location().toString() + " ("
                    + net.minecraft.core.registries.BuiltInRegistries.STRUCTURE_TYPE.getKey(holder.value().type()) + ")";
            if (found == null) {
                lines.add(String.format("%-80s none within 160 chunks", id));
                return;
            }
            var pos = found.getFirst();
            var chunk = level.getChunk(pos.getX() >> 4, pos.getZ() >> 4,
                    net.minecraft.world.level.chunk.status.ChunkStatus.STRUCTURE_STARTS);
            var start = chunk.getStartForStructure(holder.value());
            if (start == null || !start.isValid()) {
                lines.add(String.format("%-80s %-22s no start", id, pos.toShortString()));
                return;
            }
            var box = start.getBoundingBox();
            int cx = box.getCenter().getX(), cz = box.getCenter().getZ();
            NoiseColumn column = generator.getBaseColumn(cx, cz, level, random);
            List<String> ground = new ArrayList<>();
            boolean wasSolid = false;
            for (int y = level.getMaxBuildHeight() - 1; y >= level.getMinBuildHeight(); y--) {
                boolean solid = !column.getBlock(y).isAir();
                if (solid && !wasSolid) {
                    ground.add(String.valueOf(y));
                }
                wasSolid = solid;
            }
            lines.add(String.format("%-80s %-22s %-14s tops %s", id, cx + "," + cz, box.minY() + ".." + box.maxY(),
                    ground.isEmpty() ? "void" : String.join(" ", ground.subList(0, Math.min(4, ground.size())))));
        });
        lines.add("Starts kept clear of our sites (dropped): " + com.linc.alteredaether.worldgen.SiteClearance.dropped());
    }

    /**
     * For each structure kept clear of our sites: over the candidate spots of its structure sets within {@code cells}
     * placement cells of the origin, how many could start there at all, and how many of those SiteClearance turned
     * down. Spots are tested for each structure of a set, whatever the set's own pick would be.
     */
    private static void clearanceSurvey(ServerLevel level, int cells, List<String> lines) {
        var registries = level.registryAccess();
        var structures = registries.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        var sets = registries.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
        var chunkSource = level.getChunkSource();
        ChunkGenerator generator = chunkSource.getGenerator();
        long seed = level.getSeed();
        lines.add("Clearance survey over " + cells + " cells each way:");
        java.util.List<net.minecraft.core.Holder<net.minecraft.world.level.levelgen.structure.Structure>> surveyed =
                new java.util.ArrayList<>();
        structures.getTagOrEmpty(com.linc.alteredaether.AATags.CLEAR_OF_SITES).forEach(surveyed::add);
        for (String extra : List.of("aether:gold_dungeon", "aether:silver_dungeon", "deep_aether:brass_dungeon")) {
            structures.getHolder(net.minecraft.resources.ResourceLocation.parse(extra)).ifPresent(surveyed::add);
        }
        surveyed.forEach(holder -> {
            int candidates = 0, fits = 0, nearby = 0, dropped = 0;
            long started = System.nanoTime();
            for (var set : sets) {
                if (set.structures().stream().noneMatch(e -> e.structure().equals(holder))
                        || !(set.placement() instanceof net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement spread)) {
                    continue;
                }
                for (int cx = -cells; cx < cells; cx++) {
                    for (int cz = -cells; cz < cells; cz++) {
                        var chunk = spread.getPotentialStructureChunk(seed, cx * spread.spacing(), cz * spread.spacing());
                        var structure = holder.value();
                        var context = new net.minecraft.world.level.levelgen.structure.Structure.GenerationContext(
                                registries, generator, generator.getBiomeSource(), chunkSource.randomState(),
                                level.getStructureManager(), seed, chunk, level, structure.biomes()::contains);
                        int before = com.linc.alteredaether.worldgen.SiteClearance.dropped();
                        int foundBefore = com.linc.alteredaether.worldgen.NearbyTries.found();
                        candidates++;
                        if (structure.findValidGenerationPoint(context).isPresent()) {
                            fits++;
                            nearby += com.linc.alteredaether.worldgen.NearbyTries.found() > foundBefore ? 1 : 0;
                        }
                        // counts spots where SiteClearance turned down a try, whether or not another then fitted
                        dropped += com.linc.alteredaether.worldgen.SiteClearance.dropped() > before ? 1 : 0;
                    }
                }
            }
            lines.add(String.format("  %-44s %5d spots, %4d start (%d by a nearby try), %4d with a try dropped for our"
                    + " sites (%.1f s)", holder.getRegisteredName(), candidates, fits, nearby, dropped,
                    (System.nanoTime() - started) / 1e9));
        });
        lines.add("  floating heights: " + com.linc.alteredaether.worldgen.FloatingHeights.counts());
    }

    /**
     * Integrated API's terrain check for Integrated Aether's outposts, redone at each candidate spot of their set: the
     * ground at the middle of the 3x3 chunks round the start must all be there, at least Y 30 (remapped in the tall
     * Aether), and within 4 of each other (6 when tall). Counts why spots fail, and how far apart the ground is.
     */
    private static void outpostTerrain(ServerLevel level, int cells, List<String> lines) {
        var sets = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
        var set = sets.get(net.minecraft.resources.ResourceLocation.parse("integrated_aether:outposts"));
        if (set == null || !(set.placement() instanceof net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement spread)) {
            return;
        }
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        boolean tall = level.getMinBuildHeight() < 0;
        int minY = tall ? com.linc.alteredaether.worldgen.tall.TallRemap.remap(30) : 30;
        int allowed = tall ? com.linc.alteredaether.worldgen.tall.TallRemap.remapOffset(4) : 4;
        int spots = 0, voids = 0, low = 0, steep = 0, liquid = 0, pass = 0;
        int[] spreads = new int[6]; // <=allowed, <=8, <=12, <=20, <=40, more
        for (int cx = -cells; cx < cells; cx++) {
            for (int cz = -cells; cz < cells; cz++) {
                var chunk = spread.getPotentialStructureChunk(level.getSeed(), cx * spread.spacing(), cz * spread.spacing());
                spots++;
                int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
                boolean hole = false;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        int y = generator.getBaseHeight(((chunk.x + dx) << 4) + 7, ((chunk.z + dz) << 4) + 7,
                                net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                        hole |= y <= level.getMinBuildHeight();
                        lo = Math.min(lo, y);
                        hi = Math.max(hi, y);
                    }
                }
                int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
                int ground = generator.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,
                        level, randomState);
                boolean wet = !generator.getBaseColumn(x, z, level, randomState).getBlock(ground - 1).getFluidState().isEmpty();
                if (hole) {
                    voids++;
                    continue;
                }
                int range = hi - lo;
                spreads[range <= allowed ? 0 : range <= 8 ? 1 : range <= 12 ? 2 : range <= 20 ? 3 : range <= 40 ? 4 : 5]++;
                if (lo < minY) {
                    low++;
                } else if (range > allowed) {
                    steep++;
                } else if (wet) {
                    liquid++;
                } else {
                    pass++;
                }
            }
        }
        lines.add(String.format("Outpost terrain over %d spots (min Y %d, range %d): %d over void, %d too low, %d too steep,"
                + " %d wet, %d pass", spots, minY, allowed, voids, low, steep, liquid, pass));
        lines.add(String.format("  ground spread with no void: <=%d %d, <=8 %d, <=12 %d, <=20 %d, <=40 %d, more %d",
                allowed, spreads[0], spreads[1], spreads[2], spreads[3], spreads[4], spreads[5]));
    }

    /**
     * For each candidate outpost spot, the 13x13 chunks round it, and which of them pass Integrated API's terrain check
     * (ignoring water and our sites): how many cells would find a spot with the chosen chunk alone, with tries on a
     * 3-chunk grid out to 3 and out to 6, and with any chunk within 5.
     */
    private static void outpostWindows(ServerLevel level, int cells, List<String> lines) {
        var sets = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
        var set = sets.get(net.minecraft.resources.ResourceLocation.parse("integrated_aether:outposts"));
        if (set == null || !(set.placement() instanceof net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement spread)) {
            return;
        }
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        boolean tall = level.getMinBuildHeight() < 0;
        int minY = tall ? com.linc.alteredaether.worldgen.tall.TallRemap.remap(30) : 30;
        int allowed = tall ? com.linc.alteredaether.worldgen.tall.TallRemap.remapOffset(4) : 4;
        int spots = 0, alone = 0, ring3 = 0, ring6 = 0, any5 = 0;
        for (int cx = -cells; cx < cells; cx++) {
            for (int cz = -cells; cz < cells; cz++) {
                var chunk = spread.getPotentialStructureChunk(level.getSeed(), cx * spread.spacing(), cz * spread.spacing());
                spots++;
                int[][] h = new int[15][15];
                for (int i = 0; i < 15; i++) {
                    for (int j = 0; j < 15; j++) {
                        h[i][j] = generator.getBaseHeight(((chunk.x + i - 7) << 4) + 7, ((chunk.z + j - 7) << 4) + 7,
                                net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                    }
                }
                boolean[][] pass = new boolean[13][13];
                for (int i = 0; i < 13; i++) {
                    for (int j = 0; j < 13; j++) {
                        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
                        for (int di = 0; di < 3; di++) {
                            for (int dj = 0; dj < 3; dj++) {
                                lo = Math.min(lo, h[i + di][j + dj]);
                                hi = Math.max(hi, h[i + di][j + dj]);
                            }
                        }
                        pass[i][j] = lo > level.getMinBuildHeight() && lo >= minY && hi - lo <= allowed;
                    }
                }
                boolean a0 = pass[6][6], a3 = false, a6 = false, a5 = false;
                for (int i = 0; i < 13; i++) {
                    for (int j = 0; j < 13; j++) {
                        if (!pass[i][j]) {
                            continue;
                        }
                        int di = Math.abs(i - 6), dj = Math.abs(j - 6);
                        a3 |= di % 3 == 0 && dj % 3 == 0 && di <= 3 && dj <= 3;
                        a6 |= di % 3 == 0 && dj % 3 == 0;
                        a5 |= di <= 5 && dj <= 5;
                    }
                }
                alone += a0 ? 1 : 0;
                ring3 += a3 ? 1 : 0;
                ring6 += a6 ? 1 : 0;
                any5 += a5 ? 1 : 0;
            }
        }
        lines.add(String.format("Outpost windows over %d cells: chosen chunk %d, grid of 3 out to 3 (9 tries) %d,"
                + " out to 6 (25 tries) %d, any chunk within 5 (121) %d", spots, alone, ring3, ring6, any5));
    }

    /**
     * With Integrated Aether: how often the silver dungeon's reward chest holds a rumour map, and what enchanted
     * gravitite its trial spawners, the Meridian keepers' included, hand out (ingots, never blocks, with the gravitite
     * rework). The map rolls search for structures, which can outlast the watchdog; {@code maps} false skips them.
     */
    private static void lootCheck(ServerLevel level, boolean maps, List<String> lines) {
        var origin = new net.minecraft.world.phys.Vec3(20_000, 100, -15_000);
        int rolls = 100;
        if (maps) {
            int found = 0;
            for (int i = 0; i < rolls; i++) {
                for (var stack : roll(level, origin, "aether:chests/dungeon/silver/silver_dungeon_reward")) {
                    found += stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA) && stack.get(
                            net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().contains("altered_aether") ? 1 : 0;
                }
            }
            lines.add("Silver reward chest: " + found + " rumour maps in " + rolls + " rolls");
        }
        for (String tier : new String[]{"trial/tier_2_ominous", "trial/tier_3", "trial/tier_3_ominous",
                "meridian/keeper", "meridian/meridian_keeper"}) {
            int blocks = 0, ingots = 0;
            for (int i = 0; i < rolls; i++) {
                for (var stack : roll(level, origin, "integrated_aether:spawners/" + tier)) {
                    String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                    blocks += id.equals("aether:enchanted_gravitite") ? stack.getCount() : 0;
                    ingots += id.equals("altered_aether:enchanted_gravitite_ingot") ? stack.getCount() : 0;
                }
            }
            lines.add("Spawner " + tier + ": " + blocks + " gravitite blocks, " + ingots + " ingots in " + rolls + " rolls");
        }
    }

    private static List<net.minecraft.world.item.ItemStack> roll(ServerLevel level, net.minecraft.world.phys.Vec3 origin,
                                                               String id) {
        var table = level.getServer().reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.ResourceLocation.parse(id)));
        return table.getRandomItems(new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, origin)
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST));
    }

    /** Every basin and atoll site over the area, validated without generating anything, and why candidates failed. */
    private static void basinSurvey(ServerLevel level, int originX, int originZ, int radius, List<String> lines) {
        BasinField field = BasinField.get(level.dimension());
        if (field == null) {
            lines.add("Basins: no basin field in this world");
            return;
        }
        List<BasinSite> sites = field.sitesTouching(originX - radius, originZ - radius, originX + radius,
                originZ + radius);
        Map<String, List<BasinSite>> byType = new TreeMap<>();
        sites.forEach(site -> byType.computeIfAbsent(site.type().name().toLowerCase(), k -> new ArrayList<>()).add(site));
        lines.add(String.format("Basins: %d sites; rejected %s", sites.size(), field.rejections()));
        byType.forEach((type, list) -> lines.add(String.format("  %-16s %4d  radius avg %.1f  water level avg %.0f  e.g. %s",
                type, list.size(), list.stream().mapToDouble(BasinSite::radius).average().orElse(0),
                list.stream().mapToInt(BasinSite::waterLevel).average().orElse(0),
                list.stream().limit(3).map(site -> site.x() + "," + site.z()).toList())));
        // Basins must keep clear of every big lake. (The atolls float in the Highlands, over anything.)
        int clashes = 0;
        for (BasinSite lake : sites) {
            if (!lake.isLake()) {
                continue;
            }
            for (BasinSite other : sites) {
                if (other != lake && !other.type().atollShaped() && Math.hypot(lake.x() - other.x(),
                        lake.z() - other.z()) < lake.extent() + other.extent()) {
                    clashes++;
                    lines.add(String.format("  CLASH: lake at %d,%d overlaps a %s at %d,%d", lake.x(), lake.z(),
                            other.type().name().toLowerCase(), other.x(), other.z()));
                }
            }
        }
        lines.add("  big lake clashes: " + clashes);
    }

    /** Every river over the area, planned without generating anything: arms, ends, falls, and why springs failed. */
    private static void riverSurvey(ServerLevel level, int originX, int originZ, int radius, List<String> lines) {
        com.linc.alteredaether.worldgen.basin.RiverField field =
                com.linc.alteredaether.worldgen.basin.RiverField.get(level.dimension());
        if (field == null) {
            lines.add("Rivers: no river field in this world");
            return;
        }
        int cells = 0;
        List<com.linc.alteredaether.worldgen.basin.RiverSite> found = new ArrayList<>();
        int cell = field.cell();
        for (int cx = Math.floorDiv(originX - radius, cell); cx <= Math.floorDiv(originX + radius, cell); cx++) {
            for (int cz = Math.floorDiv(originZ - radius, cell); cz <= Math.floorDiv(originZ + radius, cell); cz++) {
                cells++;
                found.addAll(field.riversInCell(cx, cz));
            }
        }
        lines.add(String.format("Rivers: %d in %d cells (search %.0f ms, slowest cell %.0f ms); rejected %s",
                found.size(), cells, field.searchMillis(), field.slowestMillis(), field.rejections()));
        Map<String, Integer> ends = new TreeMap<>();
        for (var river : found) {
            StringBuilder arms = new StringBuilder();
            for (var arm : river.arms()) {
                ends.merge(arm.end().name().toLowerCase(), 1, Integer::sum);
                arms.append(String.format(" [%s %.0f long, %d falls, %d->%d]", arm.end().name().toLowerCase(),
                        arm.length(), arm.falls(), arm.level(0), arm.level(arm.samples() - 1)));
            }
            lines.add(String.format("  spring %d,%d level %d in %s:%s", river.x(), river.z(), river.springLevel(),
                    level.getBiome(new net.minecraft.core.BlockPos(river.x(), river.springLevel(), river.z()))
                            .unwrapKey().map(k -> k.location().toString()).orElse("?"), arms));
        }
        lines.add("  ends: " + ends);
        com.linc.alteredaether.worldgen.basin.CreekField creeks =
                com.linc.alteredaether.worldgen.basin.CreekField.get(level.dimension());
        if (creeks == null) {
            lines.add("Creeks: no creek field in this world");
            return;
        }
        int creekCells = 0, fountains = 0;
        List<com.linc.alteredaether.worldgen.basin.CreekSite> sites = new ArrayList<>();
        int cc = creeks.cell();
        for (int cx = Math.floorDiv(originX - radius, cc); cx <= Math.floorDiv(originX + radius, cc); cx++) {
            for (int cz = Math.floorDiv(originZ - radius, cc); cz <= Math.floorDiv(originZ + radius, cc); cz++) {
                creekCells++;
                creeks.creekInCell(cx, cz).ifPresent(sites::add);
            }
        }
        for (var creek : sites) {
            fountains += creek.fountain() > 0 ? 1 : 0;
        }
        lines.add(String.format("Creeks: %d in %d cells, %d with fountains; stream length avg %.0f; rejected %s",
                sites.size(), creekCells, fountains,
                sites.stream().mapToDouble(c -> c.streamLength()).average().orElse(0), creeks.rejections()));
        sites.stream().limit(5).forEach(c -> lines.add(String.format("  pond %d,%d level %d radius %.1f stream %.0f",
                c.x(), c.z(), c.level(), c.pondRadius(), c.streamLength())));
    }

    /**
     * The tall Aether's cloud sheet over the area. On a fine 2D grid: how much of the world keeps its sheet once the
     * landforms have taken theirs. At the column samples where the sheet is whole: whether any ground surface lies in
     * or just above the sheet's band, how many columns have land at all, and how much of the sheet is hole.
     */
    private static void seaSurvey(ServerLevel level, int originX, int originZ, int radius, int step, List<String> lines) {
        CloudSea sea = CloudSea.terrain(level.dimension());
        if (sea == null) {
            lines.add("Cloud sheet: none in this world");
            return;
        }
        int fine = Math.max(16, radius / 250);
        int n = 2 * radius / fine + 1, sheeted = 0;
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                sheeted += sea.weight(originX - radius + i * fine, originZ - radius + j * fine) > 0.5 ? 1 : 0;
            }
        }
        lines.add(String.format("Cloud sheet: covers %.1f%% (grid %d)", 100.0 * sheeted / (n * n), fine));

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState random = level.getChunkSource().randomState();
        int columns = 0, land = 0, ground = 0, holes = 0;
        int[] span = new int[2];
        for (int x = originX - radius; x <= originX + radius; x += step) {
            for (int z = originZ - radius; z <= originZ + radius; z += step) {
                double w = sea.weight(x, z);
                if (w < 0.9) {
                    continue;
                }
                columns++;
                holes += sea.span(x, z, w, span) ? 0 : 1;
                NoiseColumn column = generator.getBaseColumn(x, z, level, random);
                boolean anyLand = false, low = false;
                for (int y = level.getMinBuildHeight(); y < 8; y++) {
                    boolean solid = !column.getBlock(y).isAir() && column.getBlock(y).getFluidState().isEmpty();
                    anyLand |= solid;
                    if (solid && y >= -40 && column.getBlock(y + 1).isAir()) {
                        low = true;
                    }
                }
                land += anyLand ? 1 : 0;
                ground += low ? 1 : 0;
            }
        }
        lines.add(String.format("  open sheet columns %d: %.0f%% with land below y 8, %.1f%% with ground at y -40..7, "
                        + "%.0f%% hole", columns, columns == 0 ? 0 : 100.0 * land / columns,
                columns == 0 ? 0 : 100.0 * ground / columns, columns == 0 ? 0 : 100.0 * holes / columns));
    }

    /** Every landmark over the area by type, with how each turned out where that varies. */
    private static void landmarkSurvey(ServerLevel level, int originX, int originZ, int radius, List<String> lines) {
        LandmarkField field = LandmarkField.get(level.dimension());
        if (field == null) {
            lines.add("Landmarks: no landmark field in this world");
            return;
        }
        Map<String, Map<String, Integer>> byType = new TreeMap<>();
        field.touching(originX - radius, originZ - radius, originX + radius, originZ + radius).forEach(site ->
                byType.computeIfAbsent(site.type().id(), k -> new TreeMap<>()).merge(site.detail(), 1, Integer::sum));
        lines.add("Landmarks:");
        byType.forEach((type, details) -> lines.add(String.format("  %-16s %4d  %s", type,
                details.values().stream().mapToInt(Integer::intValue).sum(), details.keySet().equals(java.util.Set.of(""))
                        ? "" : details)));
    }

    /**
     * One of our terrain density functions on its own, wired to this world's noises, for comparing a landform's raw
     * shape with what the blended terrain makes of it. Blended noises get a fixed seed; the shape statistics don't
     * depend on it.
     */
    private static DensityFunction probe(ServerLevel level, RandomState random, String name) {
        return level.registryAccess().registryOrThrow(Registries.DENSITY_FUNCTION)
                .getOptional(AlteredAether.id(name))
                .map(function -> function.mapAll(new DensityFunction.Visitor() {
                    @Override
                    public DensityFunction apply(DensityFunction f) {
                        return f instanceof BlendedNoise blended
                                ? blended.withNewRandom(new LegacyRandomSource(level.getSeed())) : f;
                    }

                    @Override
                    public DensityFunction.NoiseHolder visitNoise(DensityFunction.NoiseHolder holder) {
                        return holder.noiseData().unwrapKey()
                                .map(key -> new DensityFunction.NoiseHolder(holder.noiseData(),
                                        random.getOrCreateNoise(key)))
                                .orElse(holder);
                    }
                }))
                .orElse(null);
    }

    private WorldgenReport() {
    }
}
