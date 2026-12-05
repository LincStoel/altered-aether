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
package com.linc.alteredaether.compat.create.solar;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/**
 * Steam from a solar receiver: a light, hot gas that lives only in pipes and tanks. It has no block or bucket, and
 * anything that would pour it out lets it vanish into the air instead.
 */
public class SteamFluidType extends FluidType {
    /** Any mod's steam: what a Create boiler takes as heat and water (see {@link SteamBoiler}). */
    public static final TagKey<Fluid> STEAM = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath("c", "steam"));

    public SteamFluidType(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isVaporizedOnPlacement(Level level, BlockPos pos, FluidStack stack) {
        return true;
    }
}
