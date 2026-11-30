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

import com.linc.alteredaether.essence.QuintessenceFluidType;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.OpenEndedPipe;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Create's open-ended pipe boils water away only in the Nether and asks no fluid type, so it would pour Liquid
 * Quintessence out anywhere. This sends quintessence outside the Aether down the same hiss-and-vanish path as water in
 * the Nether (see QuintessenceFluidType). Applied only with Create (see AAMixinPlugin); it fails quietly if Create
 * changes the method, and CreateQuintessenceCheck is what notices.
 */
@Mixin(value = OpenEndedPipe.class, remap = false)
public abstract class CreateOpenPipeMixin {
    @Shadow
    private Level world;

    @WrapOperation(method = "provideFluidToSpace", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/dimension/DimensionType;ultraWarm()Z"))
    private boolean altered_aether$boilsHere(DimensionType type, Operation<Boolean> original, FluidStack fluid,
                                             boolean simulate) {
        return original.call(type) || QuintessenceFluidType.boilsAway(world, fluid);
    }

    @WrapOperation(method = "provideFluidToSpace", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/fluid/FluidHelper;isTag(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/minecraft/tags/TagKey;)Z"))
    private boolean altered_aether$boilsAway(FluidStack stack, TagKey<Fluid> tag, Operation<Boolean> original) {
        return original.call(stack, tag) || QuintessenceFluidType.boilsAway(world, stack);
    }
}
