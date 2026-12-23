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

import com.aetherteam.aether.world.feature.CrystalIslandFeature;
import com.linc.alteredaether.worldgen.feature.NativeAllays;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * One to three allays round the tree of every crystal island ({@link NativeAllays}). The island grows its crystal tree
 * on the block above the origin and returns true only when the tree grew.
 *
 * <p>A mixin rather than our own feature in the island's place: taking {@code aether:crystal_island} out of the biomes
 * and adding a replacement would shift every later feature's index, and with it their random seeds (see
 * docs/worldgen-performance.md, section 4). This also reaches every biome that lists the island, Deep Aether's too.
 */
@Mixin(CrystalIslandFeature.class)
public abstract class CrystalIslandAllaysMixin {
    @Inject(method = "place", at = @At("RETURN"))
    private void altered_aether$allays(FeaturePlaceContext<NoneFeatureConfiguration> context,
                                       CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            NativeAllays.around(context.level(), context.random(), context.origin().above(),
                    1 + context.random().nextInt(3));
        }
    }
}
