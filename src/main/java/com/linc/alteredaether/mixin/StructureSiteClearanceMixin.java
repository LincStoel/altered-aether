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
package com.linc.alteredaether.mixin;

import com.linc.alteredaether.worldgen.FloatingHeights;
import com.linc.alteredaether.worldgen.NearbyTries;
import com.linc.alteredaether.worldgen.OutpostGround;
import com.linc.alteredaether.worldgen.SiteClearance;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * A tagged structure finds no spot where its pieces would land on one of our sites (see {@link SiteClearance}), and
 * one finding no spot at its chunk may try the chunks round it (see {@link NearbyTries}). Integrated Aether's floating
 * structures are first set at their tall-Aether heights, or given up where terrain reaches into them (see
 * {@link FloatingHeights}), and the outposts are set level with the ground (see {@link OutpostGround}).
 */
@Mixin(Structure.class)
public abstract class StructureSiteClearanceMixin {
    @ModifyReturnValue(method = "findValidGenerationPoint", at = @At("RETURN"))
    private Optional<Structure.GenerationStub> altered_aether$keepClearOfSites(Optional<Structure.GenerationStub> point,
                                                                             Structure.GenerationContext context) {
        Optional<Structure.GenerationStub> placed = FloatingHeights.place(point, (Structure) (Object) this, context);
        Optional<Structure.GenerationStub> checked = SiteClearance.check(placed, (Structure) (Object) this, context);
        // a nearby try's point comes back through here, already set
        return checked.isPresent() ? OutpostGround.set(checked, (Structure) (Object) this, context)
                : NearbyTries.retry((Structure) (Object) this, context);
    }
}
