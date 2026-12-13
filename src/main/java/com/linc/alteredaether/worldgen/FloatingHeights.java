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
package com.linc.alteredaether.worldgen;

import com.linc.alteredaether.mixin.SinglePoolElementAccessor;
import com.linc.alteredaether.mixin.StructureTemplateAccessor;
import com.linc.alteredaether.worldgen.grove.Giant;
import com.linc.alteredaether.worldgen.grove.GroveField;
import com.linc.alteredaether.worldgen.grove.shape.Bounds;
import com.linc.alteredaether.worldgen.tall.TallRemap;
import com.mojang.datafixers.util.Either;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Heights for Integrated Aether's floating structures in the tall Aether, and a check that no terrain reaches into
 * them. Its dungeons and observatory are placed at fixed heights made for the stock Aether, where they hang clear of
 * the islands; among the tall Aether's taller islands and giant trees they cut into them.
 *
 * <ul>
 * <li>The Meridian Observatory's lowest block goes at Y 140, lifted a block at a time up to 158 (where its top meets
 * the build limit) until it is 10 blocks clear of the terrain and giant trees under each of its pieces.</li>
 * <li>The gold dungeon's lowest block goes at Y 180, the silver dungeon's at 190.</li>
 * <li>The wrecked skiff and the brass dungeon keep their heights.</li>
 * </ul>
 *
 * Each is then given up where terrain or a giant tree reaches into any of its pieces (2 blocks round them), so it
 * generates elsewhere. The lowest block is read from the pieces' templates, since a piece's box can hold empty rows.
 * Terrain is the noise terrain, sampled down columns 8 apart (and at every piece's edges); trees and other features
 * don't exist yet, but the giants are known in advance. Only Integrated API structures of these ids are touched, so
 * without Integrated Aether the Aether's own dungeons keep their own placement.
 */
public final class FloatingHeights {
    private record Rule(boolean move, int bottom, int highest, int clearance) {
    }

    private static final Rule KEEP = new Rule(false, 0, 0, 0);
    private static final Map<ResourceLocation, Rule> RULES = Map.of(
            ResourceLocation.fromNamespaceAndPath("integrated_aether", "meridian_observatory"), new Rule(true, 140, 158, 10),
            ResourceLocation.fromNamespaceAndPath("aether", "gold_dungeon"), new Rule(true, 180, 180, 0),
            ResourceLocation.fromNamespaceAndPath("aether", "silver_dungeon"), new Rule(true, 190, 190, 0),
            ResourceLocation.fromNamespaceAndPath("integrated_aether", "wrecked_skiff"), KEEP,
            ResourceLocation.fromNamespaceAndPath("deep_aether", "brass_dungeon"), KEEP);
    private static final int MARGIN = 2;
    private static final int STEP = 8;
    private static final ResourceKey<Level> THE_AETHER =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("aether", "the_aether"));
    private static final ResourceKey<NoiseGeneratorSettings> SKYLANDS = ResourceKey.create(Registries.NOISE_SETTINGS,
            ResourceLocation.fromNamespaceAndPath("aether", "skylands"));
    /** A template's lowest block above its own floor, by template. */
    private static final Map<StructureTemplate, Integer> LOWEST = Collections.synchronizedMap(new WeakHashMap<>());
    private static final AtomicInteger PLACED = new AtomicInteger();
    private static final AtomicInteger LIFTED = new AtomicInteger();
    private static final AtomicInteger SKIPPED = new AtomicInteger();

    private FloatingHeights() {
    }

    /** The generation point moved to its height, or none if terrain reaches into it there. */
    public static Optional<Structure.GenerationStub> place(Optional<Structure.GenerationStub> point, Structure structure,
                                                          Structure.GenerationContext context) {
        if (point.isEmpty() || !(context.chunkGenerator() instanceof NoiseBasedChunkGenerator noise)
                || !noise.generatorSettings().is(SKYLANDS) || !TallRemap.isTallAether(context.chunkGenerator(),
                Math.max(context.heightAccessor().getMinBuildHeight(), context.chunkGenerator().getMinY()))) {
            return point;
        }
        ResourceLocation type = BuiltInRegistries.STRUCTURE_TYPE.getKey(structure.type());
        ResourceLocation id = context.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure);
        Rule rule = type == null || !type.getNamespace().equals("integrated_api") || id == null ? null : RULES.get(id);
        if (rule == null) {
            return point;
        }
        Structure.GenerationStub stub = point.get();
        StructurePiecesBuilder builder = stub.getPiecesBuilder();
        if (builder.isEmpty()) {
            return point;
        }
        List<StructurePiece> pieces = builder.build().pieces();
        int lowest = Integer.MAX_VALUE, top = Integer.MIN_VALUE;
        for (StructurePiece piece : pieces) {
            lowest = Math.min(lowest, lowestBlock(piece, context.structureTemplateManager()));
            top = Math.max(top, piece.getBoundingBox().maxY());
        }
        int from = rule.move() ? rule.bottom() - lowest : 0;
        int to = Math.min(rule.move() ? rule.highest() - lowest : 0,
                context.heightAccessor().getMaxBuildHeight() - 1 - top);
        BoundingBox box = builder.build().calculateBoundingBox();
        GroveField groves = GroveField.get(THE_AETHER);
        List<Giant> giants = groves == null ? List.of()
                : groves.touching(box.minX() - MARGIN, box.minZ() - MARGIN, box.maxX() + MARGIN, box.maxZ() + MARGIN);
        Map<Long, NoiseColumn> columns = new HashMap<>();
        for (int dy = from; dy <= to; dy++) {
            if (clear(pieces, dy, rule.clearance(), giants, columns, context)) {
                builder.offsetPiecesVertically(dy);
                PLACED.incrementAndGet();
                if (dy > from) {
                    LIFTED.incrementAndGet();
                }
                return Optional.of(new Structure.GenerationStub(stub.position().above(dy), Either.right(builder)));
            }
        }
        SKIPPED.incrementAndGet();
        return Optional.empty();
    }

    /** Whether, raised by dy, no terrain or giant comes within the margin of a piece, or within clearance under it. */
    private static boolean clear(List<StructurePiece> pieces, int dy, int clearance, List<Giant> giants,
                                 Map<Long, NoiseColumn> columns, Structure.GenerationContext context) {
        int floor = context.heightAccessor().getMinBuildHeight(), ceiling = context.heightAccessor().getMaxBuildHeight() - 1;
        for (StructurePiece piece : pieces) {
            BoundingBox b = piece.getBoundingBox();
            int lo = Math.max(floor, b.minY() + dy - Math.max(clearance, MARGIN)), hi = Math.min(ceiling, b.maxY() + dy + MARGIN);
            int minX = b.minX() - MARGIN, maxX = b.maxX() + MARGIN, minZ = b.minZ() - MARGIN, maxZ = b.maxZ() + MARGIN;
            for (Giant giant : giants) {
                Bounds g = giant.bounds();
                if (g.maxX() >= minX && g.minX() <= maxX && g.maxZ() >= minZ && g.minZ() <= maxZ
                        && g.maxY() >= lo && g.minY() <= hi) {
                    return false;
                }
            }
            for (int x = minX; ; x = Math.min(x + STEP, maxX)) {
                for (int z = minZ; ; z = Math.min(z + STEP, maxZ)) {
                    int cx = x, cz = z;
                    NoiseColumn column = columns.computeIfAbsent(((long) x << 32) ^ (z & 0xFFFFFFFFL), k -> context
                            .chunkGenerator().getBaseColumn(cx, cz, context.heightAccessor(), context.randomState()));
                    for (int y = lo; y <= hi; y++) {
                        if (!column.getBlock(y).isAir()) {
                            return false;
                        }
                    }
                    if (z == maxZ) {
                        break;
                    }
                }
                if (x == maxX) {
                    break;
                }
            }
        }
        return true;
    }

    /** The piece's lowest block, from its template if it has one; otherwise the bottom of its box. */
    static int lowestBlock(StructurePiece piece, StructureTemplateManager manager) {
        if (piece instanceof PoolElementStructurePiece pool && pool.getElement() instanceof SinglePoolElement single) {
            StructureTemplate template = ((SinglePoolElementAccessor) (Object) single).altered_aether$template(manager);
            int local = LOWEST.computeIfAbsent(template, FloatingHeights::lowestInTemplate);
            if (local != Integer.MAX_VALUE) {
                return pool.getPosition().getY() + local;
            }
        }
        return piece.getBoundingBox().minY();
    }

    private static int lowestInTemplate(StructureTemplate template) {
        int lowest = Integer.MAX_VALUE;
        for (StructureTemplate.Palette palette : ((StructureTemplateAccessor) template).altered_aether$palettes()) {
            for (StructureTemplate.StructureBlockInfo info : palette.blocks()) {
                BlockState state = info.state();
                if (!state.isAir() && !state.is(Blocks.STRUCTURE_VOID) && !state.is(Blocks.JIGSAW)) {
                    lowest = Math.min(lowest, info.pos().getY());
                }
            }
        }
        return lowest;
    }

    /** Structures placed, lifted above their usual height, and given up, since the game started, for the debug tools. */
    public static String counts() {
        return PLACED.get() + " placed, " + LIFTED.get() + " lifted, " + SKIPPED.get() + " given up";
    }
}
