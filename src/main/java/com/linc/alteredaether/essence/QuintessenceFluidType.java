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
package com.linc.alteredaether.essence;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/** Liquid Quintessence's fluid type: it can only be poured out in the Aether; anywhere else it boils away. */
public class QuintessenceFluidType extends FluidType {
    private static final ResourceKey<Level> THE_AETHER =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("aether", "the_aether"));

    public QuintessenceFluidType(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isVaporizedOnPlacement(Level level, BlockPos pos, FluidStack stack) {
        return boilsAway(level);
    }

    /** Whether quintessence poured out in {@code level} boils away: anywhere but the Aether. */
    public static boolean boilsAway(Level level) {
        return !level.dimension().equals(THE_AETHER);
    }

    /** Whether {@code stack} is quintessence that would boil away if poured out in {@code level}. */
    public static boolean boilsAway(Level level, FluidStack stack) {
        return stack.getFluidType() == EssenceRegistries.QUINTESSENCE_TYPE.get() && boilsAway(level);
    }
}
