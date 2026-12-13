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
 * Integrated Aether's outposts set level with the ground, and the terrain adaptation round them taking the ground at
 * their floor. Each outpost's template carries its own buried foundation, a few layers of holystone and dirt under
 * its grass floor, and is sunk by its start offset below the average ground height, the top solid block. That leaves
 * the grass floor one row under the surface, so the outposts are raised one block: the floor then takes the top
 * block's place. The surveyor's post is raised one more, its limestone platform standing a block proud of the ground.
 *
 * <p>A thin beard takes the ground as one row over a piece's bottom, the bottom of the foundation here, and carved the
 * land round the shallow outposts down to it, leaving each in a pit. Their ground is set at the row over the natural
 * ground. The zanite prospect's deep rock base already fills the carved band and sits well, so its
 * ground is left alone.
 */
public final class OutpostGround {
    /** Sunk: its start offset; raise: blocks it is raised; ground: whether its beard's ground is set. */
    private record Outpost(int sunk, int raise, boolean ground) {
    }

    private static final Map<ResourceLocation, Outpost> OUTPOSTS = Map.of(
            ResourceLocation.fromNamespaceAndPath("integrated_aether", "moa_roost"), new Outpost(5, 1, true),
            ResourceLocation.fromNamespaceAndPath("integrated_aether", "surveyors_post"), new Outpost(5, 2, true),
            ResourceLocation.fromNamespaceAndPath("integrated_aether", "skyroot_waystation"), new Outpost(6, 1, true),
            ResourceLocation.fromNamespaceAndPath("integrated_aether", "zanite_prospect"), new Outpost(10, 1, false));

    private OutpostGround() {
    }

    /**
     * The point raised, with its pieces' ground set at the natural ground, for the outposts above; otherwise
     * unchanged. Call once per point: a nearby try's point has already been through here.
     */
    public static Optional<Structure.GenerationStub> set(Optional<Structure.GenerationStub> point, Structure structure,
                                                        Structure.GenerationContext context) {
        if (point.isEmpty()) {
            return point;
        }
        ResourceLocation type = BuiltInRegistries.STRUCTURE_TYPE.getKey(structure.type());
        ResourceLocation id = context.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure);
        Outpost outpost = type == null || !type.getNamespace().equals("integrated_api") || id == null ? null
                : OUTPOSTS.get(id);
        if (outpost == null) {
            return point;
        }
        StructurePiecesBuilder builder = point.get().getPiecesBuilder();
        if (outpost.ground()) {
            for (StructurePiece piece : builder.build().pieces()) {
                if (piece instanceof PoolElementStructurePiece pool) {
                    // the row over the natural ground, in the piece's own rows once raised
                    ((PoolElementStructurePieceAccessor) pool).altered_aether$setGroundLevelDelta(
                            outpost.sunk() + 1 - outpost.raise());
                }
            }
        }
        builder.offsetPiecesVertically(outpost.raise());
        return Optional.of(new Structure.GenerationStub(point.get().position().above(outpost.raise()),
                Either.right(builder)));
    }
}
