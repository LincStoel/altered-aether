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
package com.linc.alteredaether.worldgen.density;

import com.linc.alteredaether.worldgen.surface.IslandBase;
import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.config.AACommonConfig;
import com.linc.alteredaether.worldgen.WorldgenConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import com.linc.alteredaether.worldgen.basin.BasinField;
import com.linc.alteredaether.worldgen.basin.RiverField;
import com.linc.alteredaether.worldgen.SiteWarmer;
import com.linc.alteredaether.worldgen.TerrainProbe;
import com.linc.alteredaether.worldgen.grove.BreakField;
import com.linc.alteredaether.worldgen.grove.GroveField;
import com.linc.alteredaether.worldgen.landmark.LandmarkField;
import com.linc.alteredaether.worldgen.essence.EssenceField;
import com.linc.alteredaether.worldgen.sea.CloudSea;
import com.linc.alteredaether.worldgen.skirt.SkirtField;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import terrablender.worldgen.IExtendedParameterList;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hands each world's TerraBlender region map to the {@link RegionMask}s in its noise router. Runs on level load,
 * before any chunk of that level is generated. The parameter list is bound even if TerraBlender hasn't populated it
 * yet; the mask checks {@code isInitialized()} on every lookup.
 */
@EventBusSubscriber(modid = AlteredAether.MOD_ID)
public final class RegionBinding {
    private static final Map<ResourceKey<Level>, RegionMask.Solver> SOLVERS = new ConcurrentHashMap<>();

    /** The region mask at a point in a loaded level, for debugging; 0 where the level has no mask. */
    public static double maskAt(ServerLevel level, int x, int z) {
        RegionMask.Solver solver = SOLVERS.get(level.dimension());
        return solver == null ? 0 : solver.sample(x, z);
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Set<RegionMask.Binding> bindings = Collections.newSetFromMap(new IdentityHashMap<>());
        List<BasinCarve> carves = new ArrayList<>();
        List<Atoll> atolls = new ArrayList<>();
        Set<VoronoiFracture.Binding> fractures = Collections.newSetFromMap(new IdentityHashMap<>());
        List<GroveBreak> breaks = new ArrayList<>();
        List<CloudSeaMarker> seas = new ArrayList<>();
        List<BiomeEdge> edges = new ArrayList<>();
        List<IslandMass> masses = new ArrayList<>();
        List<CaveCarve> caves = new ArrayList<>();
        List<PlateauStacks> stacks = new ArrayList<>();
        List<HighlandsMarker> highlands = new ArrayList<>();
        List<RegionMask> masks = new ArrayList<>();
        RandomState randomState = level.getChunkSource().randomState();
        randomState.router().mapAll(new DensityFunction.Visitor() {
            @Override
            public DensityFunction apply(DensityFunction function) {
                if (function instanceof RegionMask mask && mask.binding() != null) {
                    bindings.add(mask.binding());
                    masks.add(mask);
                } else if (function instanceof BasinCarve carve && carve.binding() != null) {
                    carves.add(carve);
                } else if (function instanceof Atoll atoll && atoll.binding() != null) {
                    atolls.add(atoll);
                } else if (function instanceof VoronoiFracture fracture && fracture.binding() != null) {
                    fractures.add(fracture.binding());
                } else if (function instanceof GroveBreak groveBreak && groveBreak.binding() != null) {
                    breaks.add(groveBreak);
                } else if (function instanceof CloudSeaMarker sea) {
                    seas.add(sea);
                } else if (function instanceof HighlandsMarker marker) {
                    highlands.add(marker);
                } else if (function instanceof BiomeEdge edge && edge.binding() != null) {
                    edges.add(edge);
                } else if (function instanceof IslandMass mass && mass.binding() != null) {
                    masses.add(mass);
                } else if (function instanceof CaveCarve cave && cave.binding() != null) {
                    caves.add(cave);
                } else if (function instanceof PlateauStacks stack && stack.binding() != null) {
                    stacks.add(stack);
                }
                return function;
            }
        });
        // The cloud sea's sheet, in the tall Aether, whose terrain alone carries the marker.
        if (!seas.isEmpty() && level.getMinBuildHeight() < 0) {
            CloudSea.put(level.dimension(), new CloudSea(level.getSeed(), seas.getFirst().argument()));
        }
        if (bindings.isEmpty()) {
            return;
        }
        BiomeSource source = level.getChunkSource().getGenerator().getBiomeSource();
        if (source instanceof MultiNoiseBiomeSource multiNoise
                && multiNoise.parameters() instanceof IExtendedParameterList<?> parameters) {
            RegionMask.Solver solver = new RegionMask.Solver(parameters, WorldgenConfig.get(AACommonConfig.REGION_FALLOFF));
            bindings.forEach(binding -> binding.bind(solver));
            SOLVERS.put(level.dimension(), solver);
            AlteredAether.LOGGER.info("Bound Altered Aether's region mask for {}", level.dimension().location());
            bindEdges(level, randomState, source, edges);
            // The island mass is read off its own argument: the Aether's islands before any of them is shed.
            if (!masses.isEmpty()) {
                IslandMass first = masses.getFirst();
                ColumnMassField field = new ColumnMassField(TerrainProbe.columnMemo(first.argument()), first.radius(),
                        first.minY(), first.maxY());
                masses.forEach(mass -> mass.binding().bind(field));
                ColumnMassField.put(level.dimension(), field);
            }
            bindFields(level, randomState, source, masks.getFirst(), carves, atolls, fractures, breaks, caves, stacks);
            // The Essence Channels on the Highlands, in the tall Aether, whose terrain alone carries the marker. Its
            // biome edges and island mass were bound above, with the terrain's own.
            if (!highlands.isEmpty() && level.getMinBuildHeight() < 0) {
                HighlandsMarker marker = (HighlandsMarker) TerrainProbe.columnMemo(highlands.getFirst());
                EssenceField.put(level.dimension(), new EssenceField(level.getSeed(), marker.footprint(),
                        marker.presence(), marker.top(), BasinField.get(level.dimension())));
                // The creeks: their islets grown by the atoll function over the Highlands, their water carved with
                // the basins.
                if (!atolls.isEmpty() && !carves.isEmpty()) {
                    com.linc.alteredaether.worldgen.basin.CreekField creeks =
                            new com.linc.alteredaether.worldgen.basin.CreekField(level.getSeed(), marker.footprint(),
                                    marker.presence(), marker.top(), BasinField.get(level.dimension()));
                    atolls.forEach(a -> a.binding().bindCreeks(creeks));
                    carves.forEach(c -> c.binding().bindCreeks(creeks));
                    com.linc.alteredaether.worldgen.basin.CreekField.put(level.dimension(), creeks);
                }
            }
        } else {
            AlteredAether.LOGGER.warn("{} uses Altered Aether's region mask but its biome source has no TerraBlender "
                    + "regions; our landforms are disabled there.", level.dimension().location());
        }
    }

    /**
     * Builds the world's basin and landmark fields from the carve, atoll and fracture functions in its router. The
     * carve's argument, as wired here, is the exact uninterpolated terrain before any basin is cut, which is what
     * sites are checked against.
     */
    private static void bindFields(ServerLevel level, RandomState randomState, BiomeSource source, RegionMask region,
                                   List<BasinCarve> carves, List<Atoll> atolls, Set<VoronoiFracture.Binding> fractures,
                                   List<GroveBreak> breaks, List<CaveCarve> caves,
                                   List<PlateauStacks> stacks) {
        if (carves.isEmpty() && atolls.isEmpty() && fractures.isEmpty()
                || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)) {
            return;
        }
        NoiseSettings noise = generator.generatorSettings().value().noiseSettings();
        BasinCarve carve = carves.isEmpty() ? null : carves.getFirst();
        Atoll atoll = atolls.isEmpty() ? null : atolls.getFirst();
        // Sites are read off the terrain before the caves (which then keep clear of them), or, without caves, the
        // whole terrain the basins are carved from.
        DensityFunction sited = !caves.isEmpty() ? caves.getFirst().argument() : carve == null ? null : carve.argument();
        TerrainProbe probe = new TerrainProbe(source, randomState.sampler(), sited, region, noise.minY(),
                mainTop(noise));
        // Island bases (nadirite) tell a cave's roof from an underside by the terrain before the caves.
        IslandBase.bind(randomState, probe);
        double vertical = carve != null ? carve.verticalScale() : atoll != null ? atoll.verticalScale() : 1;
        BasinField basins = null;
        if (carve != null || atoll != null) {
            // The atolls, in the tall Aether's Highlands alone, take their height from the islets' level.
            BasinField field = new BasinField(level.getSeed(), probe, vertical,
                    atoll == null ? null : new BasinField.AtollSettings(atoll.level(), atoll.verticalScale()));
            carves.forEach(c -> c.binding().bind(field));
            atolls.forEach(a -> a.binding().bind(field));
            BasinField.put(level.dimension(), field);
            basins = field;
        }
        // The grove breaks, checked against the unbroken grove islands: their own function's argument.
        BreakField breakField = null;
        if (!breaks.isEmpty()) {
            GroveBreak first = breaks.getFirst();
            breakField = new BreakField(level.getSeed(), new TerrainProbe(source, randomState.sampler(),
                    first.argument(), region, noise.minY(), mainTop(noise)),
                    first.verticalScale());
            BreakField bound = breakField;
            breaks.forEach(b -> b.binding().bind(bound));
        }
        LandmarkField landmarks = new LandmarkField(level.getSeed(), probe, basins, vertical, level.getMaxBuildHeight());
        fractures.forEach(f -> f.bind(landmarks));
        LandmarkField.put(level.dimension(), landmarks);
        if (!stacks.isEmpty()) {
            com.linc.alteredaether.worldgen.landmark.StackField stackField =
                    new com.linc.alteredaether.worldgen.landmark.StackField(level.getSeed(), probe, landmarks, basins);
            stacks.forEach(stack -> stack.binding().bind(stackField));
            com.linc.alteredaether.worldgen.landmark.StackField.put(level.dimension(), stackField);
        }
        GroveField groves = new GroveField(level.getSeed(), probe, landmarks, breakField, vertical,
                level.getMaxBuildHeight());
        GroveField.put(level.dimension(), groves);
        // The rivers are the tall Aether's alone, and stop short of the giants and landmarks.
        RiverField rivers = null;
        if (level.getMinBuildHeight() < 0 && carve != null) {
            rivers = new RiverField(level.getSeed(), probe, basins, landmarks, groves);
            RiverField bound = rivers;
            carves.forEach(c -> c.binding().bindRivers(bound));
            RiverField.put(level.dimension(), rivers);
        }
        if (!caves.isEmpty()) {
            CaveField caveField = new CaveField(probe, basins, landmarks, rivers);
            caves.forEach(cave -> cave.binding().bind(caveField));
        }
        // The cloud skirts are the tall Aether's alone.
        if (level.getMinBuildHeight() < 0 && carve != null) {
            SkirtField.put(level.dimension(), new SkirtField(level.getSeed(), probe));
        }
    }

    /**
     * The top of the main island band, where every probe stops: the noise band itself reaches higher, for the
     * Highlands floating above, and a probe looking for the ground must never land on one of those. It is the
     * Highlands' floor (y 140 in the tall Aether, 136 in the stock one), under which the plateau's mesas and the
     * crags' summits now reach.
     */
    public static final int MAIN_TOP = 140;
    private static final int STOCK_MAIN_TOP = 136;

    private static int mainTop(NoiseSettings noise) {
        return Math.min(noise.minY() + noise.height(), noise.minY() < 0 ? MAIN_TOP : STOCK_MAIN_TOP);
    }

    /** The biome edge distances, read off the same biome map the world generates with. */
    private static void bindEdges(ServerLevel level, RandomState randomState, BiomeSource source, List<BiomeEdge> edges) {
        if (edges.isEmpty() || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)) {
            return;
        }
        NoiseSettings noise = generator.generatorSettings().value().noiseSettings();
        BiomeEdgeField field = new BiomeEdgeField(new TerrainProbe(source, randomState.sampler(), null, null,
                noise.minY(), mainTop(noise)));
        edges.forEach(edge -> edge.binding().bind(field.solver(edge.classifier(), edge.reach())));
        BiomeEdgeField.put(level.dimension(), field);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            SOLVERS.remove(level.dimension());
            // searches queued ahead for this world's fields go with them
            SiteWarmer.forget(BasinField.get(level.dimension()));
            SiteWarmer.forget(RiverField.get(level.dimension()));
            SiteWarmer.forget(LandmarkField.get(level.dimension()));
            SiteWarmer.forget(EssenceField.get(level.dimension()));
            IslandBase.bind(level.getChunkSource().randomState(), null);
            BiomeEdgeField.put(level.dimension(), null);
            ColumnMassField.put(level.dimension(), null);
            com.linc.alteredaether.worldgen.landmark.StackField.put(level.dimension(), null);
            BasinField.put(level.dimension(), null);
            RiverField.put(level.dimension(), null);
            com.linc.alteredaether.worldgen.basin.CreekField.put(level.dimension(), null);
            LandmarkField.put(level.dimension(), null);
            GroveField.put(level.dimension(), null);
            SkirtField.put(level.dimension(), null);
            CloudSea.put(level.dimension(), null);
            EssenceField.put(level.dimension(), null);
        }
    }

    private RegionBinding() {
    }
}
