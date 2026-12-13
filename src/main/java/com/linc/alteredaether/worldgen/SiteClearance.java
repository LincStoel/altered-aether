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

import com.linc.alteredaether.AATags;
import com.linc.alteredaether.worldgen.basin.AtollSite;
import com.linc.alteredaether.worldgen.basin.BasinField;
import com.linc.alteredaether.worldgen.basin.BasinSite;
import com.linc.alteredaether.worldgen.basin.CreekField;
import com.linc.alteredaether.worldgen.basin.RiverField;
import com.linc.alteredaether.worldgen.basin.RiverSite;
import com.linc.alteredaether.worldgen.grove.Giant;
import com.linc.alteredaether.worldgen.grove.GroveField;
import com.linc.alteredaether.worldgen.grove.shape.Bounds;
import com.linc.alteredaether.worldgen.landmark.LandmarkField;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import com.mojang.datafixers.util.Either;

import java.util.Optional;

/**
 * Keeps other mods' structures (Integrated Aether's outposts, wrecked skiff and Meridian Observatory, by the tag
 * {@code altered_aether:clear_of_sites}) off our landmarks, giant trees, lakes, atolls and rivers. Those are all built
 * before any structure is placed, so a structure starting on one would paste itself into it; instead the start is
 * dropped, as if its spot had been unsuitable.
 *
 * <p>The test is on the start's whole bounding box, grown by {@link #MARGIN}: against a giant's own box in three
 * dimensions; against a landmark's footprint (landmarks have no height to test); against water only when the
 * structure reaches down to it, so a structure floating high over a lake is left alone.
 *
 * <p>It runs in the serial structure-starts step, but only once a tagged structure has found its spot, a few per
 * thousand chunks, and the site lookups it makes are the ones the terrain there has already made.
 */
public final class SiteClearance {
    private static final int MARGIN = 4;
    /** Above the water, a lake's cleared bank (see BasinSite). */
    private static final int BANK = 12;
    private static final ResourceKey<Level> THE_AETHER =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("aether", "the_aether"));
    /** Spots checked and dropped since the game started, for the debug tools. */
    private static final java.util.concurrent.atomic.AtomicInteger CHECKED = new java.util.concurrent.atomic.AtomicInteger();
    private static final java.util.concurrent.atomic.AtomicInteger DROPPED = new java.util.concurrent.atomic.AtomicInteger();
    private static final ResourceKey<NoiseGeneratorSettings> SKYLANDS = ResourceKey.create(Registries.NOISE_SETTINGS,
            ResourceLocation.fromNamespaceAndPath("aether", "skylands"));

    /**
     * The generation point, or none if the structure is tagged and its pieces land on one of our sites. Checked where
     * a structure decides it can start, so the start check that {@code /locate}, explorer maps and the game's own
     * structure searches run agrees with what generates. The pieces are built here once, and handed on built, since a
     * jigsaw's piece consumer may move its pieces (burying) and must not run twice.
     */
    public static Optional<Structure.GenerationStub> check(Optional<Structure.GenerationStub> point, Structure structure,
                                                          Structure.GenerationContext context) {
        if (point.isEmpty() || !applies(structure, context, AATags.CLEAR_OF_SITES)) {
            return point;
        }
        Structure.GenerationStub stub = point.get();
        StructurePiecesBuilder pieces = stub.getPiecesBuilder();
        if (pieces.isEmpty()) {
            return point;
        }
        CHECKED.incrementAndGet();
        if (blocked(pieces.build().calculateBoundingBox().inflatedBy(MARGIN))) {
            DROPPED.incrementAndGet();
            return Optional.empty();
        }
        return Optional.of(new Structure.GenerationStub(stub.position(), Either.right(pieces)));
    }

    /** Whether the structure is in the tag and generating in our skylands. */
    static boolean applies(Structure structure, Structure.GenerationContext context, TagKey<Structure> tag) {
        return context.chunkGenerator() instanceof NoiseBasedChunkGenerator noise && noise.generatorSettings().is(SKYLANDS)
                && context.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(structure).is(tag);
    }

    public static int dropped() {
        return DROPPED.get();
    }

    public static int checked() {
        return CHECKED.get();
    }

    private static boolean blocked(BoundingBox box) {
        int minX = box.minX(), minZ = box.minZ(), maxX = box.maxX(), maxZ = box.maxZ();
        LandmarkField landmarks = LandmarkField.get(THE_AETHER);
        if (landmarks != null && !landmarks.touching(minX, minZ, maxX, maxZ).isEmpty()) {
            return true;
        }
        GroveField groves = GroveField.get(THE_AETHER);
        if (groves != null) {
            for (Giant giant : groves.touching(minX, minZ, maxX, maxZ)) {
                Bounds b = giant.bounds();
                if (b.minY() <= box.maxY() && b.maxY() >= box.minY()) {
                    return true;
                }
            }
        }
        BasinField basins = BasinField.get(THE_AETHER);
        if (basins != null) {
            for (BasinSite lake : basins.sitesTouching(minX, minZ, maxX, maxZ)) {
                if (box.minY() <= lake.waterLevel() + BANK) {
                    return true;
                }
            }
            for (AtollSite atoll : basins.atollsTouching(minX, minZ, maxX, maxZ)) {
                if (box.minY() <= atoll.top()) {
                    return true;
                }
            }
        }
        RiverField rivers = RiverField.get(THE_AETHER);
        if (rivers != null && reachesDown(rivers.riversTouching(minX, minZ, maxX, maxZ), box)) {
            return true;
        }
        CreekField creeks = CreekField.get(THE_AETHER);
        if (creeks != null) {
            for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
                for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                    if (reachesDown(creeks.riversInChunk(cx, cz), box)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Whether the box reaches down to any of these rivers' water, taken as high as its spring all the way. */
    private static boolean reachesDown(Iterable<RiverSite> rivers, BoundingBox box) {
        for (RiverSite river : rivers) {
            if (box.minY() <= river.springLevel() + BANK) {
                return true;
            }
        }
        return false;
    }

    private SiteClearance() {
    }
}
