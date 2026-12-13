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

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Deep Aether's cloud biomes lay their cloud sheet at a fixed Y 155 (and their puffs 20 and more above that), whatever
 * height the feature is placed at. Integrated Aether's brass dungeon there rises from Y 184 rather than hanging down
 * into the clouds as Deep Aether's own does, and so floated some 20 blocks over the sheet: with Integrated Aether, the
 * sheet and puffs are raised by 20, the sheet's top meeting the dungeon's floor. Applied only with both mods (see
 * AAMixinPlugin); {@code require = 0}, so a Deep Aether update can't stop the game starting.
 */
@Pseudo
@Mixin(targets = "io.github.razordevs.deep_aether.world.feature.features.AercloudCloudFeature")
public abstract class DeepAetherCloudLayerMixin {
    private static final String PLACE = "place(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/core/BlockPos;"
            + "Lio/github/razordevs/deep_aether/world/feature/features/configuration/AercloudCloudConfiguration;"
            + "Lnet/minecraft/util/RandomSource;Z)V";
    private static final int RAISE = 20;

    @ModifyConstant(method = PLACE, constant = @Constant(doubleValue = 155.0), require = 0)
    private double altered_aether$raiseSheet(double y) {
        return y + RAISE;
    }

    @ModifyConstant(method = PLACE, constant = @Constant(intValue = 155), require = 0)
    private int altered_aether$raisePuffs(int y) {
        return y + RAISE;
    }
}
