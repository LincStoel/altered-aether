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

import com.linc.alteredaether.mixin.PoolElementStructurePieceAccessor;
import com.mojang.datafixers.util.Either;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

import java.util.Map;
import java.util.Optional;

/**
 * Where the terrain adaptation round Integrated Aether's shallow outposts takes the ground to be. Each outpost's
 * template carries its own buried foundation, a few layers of holystone and dirt under its grass floor, and is sunk
 * that deep. A thin beard takes the ground as one block over a piece's bottom, here the bottom of the foundation, so it
 * carved the land round the outpost down towards that and left it in a pit with its foundation showing. The ground
 * is set at the grass floor instead: one block over the bottom, plus the depth it is sunk. The zanite prospect's deep
 * rock base already fills the carved band and sits well as it is, so it is left alone.
 */
public final class OutpostGround {
    private static final Map<ResourceLocation, Integer> SUNK = Map.of(
            ResourceLocation.fromNamespaceAndPath("integrated_aether", "moa_roost"), 5,
            ResourceLocation.fromNamespaceAndPath("integrated_aether", "surveyors_post"), 5,
            ResourceLocation.fromNamespaceAndPath("integrated_aether", "skyroot_waystation"), 6);

    private OutpostGround() {
    }

    /** The point with its pieces' ground set at the outpost's floor, for the outposts above; otherwise unchanged. */
    public static Optional<Structure.GenerationStub> set(Optional<Structure.GenerationStub> point, Structure structure,
                                                        Structure.GenerationContext context) {
        if (point.isEmpty()) {
            return point;
        }
        ResourceLocation type = BuiltInRegistries.STRUCTURE_TYPE.getKey(structure.type());
        ResourceLocation id = context.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure);
        Integer sunk = type == null || !type.getNamespace().equals("integrated_api") || id == null ? null : SUNK.get(id);
        if (sunk == null) {
            return point;
        }
        StructurePiecesBuilder builder = point.get().getPiecesBuilder();
        for (StructurePiece piece : builder.build().pieces()) {
            if (piece instanceof PoolElementStructurePiece pool) {
                ((PoolElementStructurePieceAccessor) pool).altered_aether$setGroundLevelDelta(1 + sunk);
            }
        }
        return Optional.of(new Structure.GenerationStub(point.get().position(), Either.right(builder)));
    }
}
